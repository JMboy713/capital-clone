package com.capital.servicing;

import static com.capital.accounting.Account.*;

import com.capital.accounting.JournalEntry;
import com.capital.accounting.JournalService;
import com.capital.calculation.DueAmount;
import com.capital.calculation.ScheduleCalculator;
import com.capital.calculation.ScheduleRow;
import com.capital.calculation.TerminationCalculator;
import com.capital.calculation.TerminationCalculator.Settlement;
import com.capital.common.BusinessException;
import com.capital.common.CommonService;
import com.capital.contract.Contract;
import com.capital.contract.ContractMapper;
import com.capital.contract.ContractService;
import com.capital.contract.ContractStatus;
import com.capital.contract.LeaseVehicle;
import com.capital.external.ExternalGateway;
import com.capital.external.VehicleClient;
import com.capital.product.ProductMapper;
import com.capital.product.ProductType;
import com.capital.servicing.ServicingRequests.MaturityInput;
import com.capital.servicing.ServicingRequests.MaturityOption;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 계약 종결: 중도해지와 리스 만기(반납·인수·재리스). */
@Service
public class ClosingOutService {
    private final ContractService contracts;
    private final ContractMapper contractMapper;
    private final ServicingMapper mapper;
    private final ReceiptService receipts;
    private final ExecutionService execution;
    private final JournalService journals;
    private final CommonService common;
    private final ProductMapper products;
    private final ExternalGateway gateway;
    private final VehicleClient vehicles;

    public ClosingOutService(ContractService contracts, ContractMapper contractMapper, ServicingMapper mapper,
            ReceiptService receipts, ExecutionService execution, JournalService journals, CommonService common,
            ProductMapper products, ExternalGateway gateway, VehicleClient vehicles) {
        this.contracts = contracts;
        this.contractMapper = contractMapper;
        this.mapper = mapper;
        this.receipts = receipts;
        this.execution = execution;
        this.journals = journals;
        this.common = common;
        this.products = products;
        this.gateway = gateway;
        this.vehicles = vehicles;
    }

    public Settlement quoteTermination(long contractId) {
        return settlement(contracts.get(contractId));
    }

    private Settlement settlement(Contract c) {
        BusinessException.require(c.live(), "정상 또는 연체 상태의 계약만 중도해지할 수 있습니다.");
        LocalDate today = common.today();
        List<ScheduleRow> rows = contractMapper.schedule(c.contractId());
        BusinessException.require(!c.productType().lease() || rows.stream().anyMatch(r -> !r.settled()),
                "모든 회차를 납부했습니다. 만기 처리를 이용하세요.");
        BigDecimal vehicleValue = c.productType().lease() ? marketValue(c, today) : BigDecimal.ZERO;
        return TerminationCalculator.calculate(new TerminationCalculator.Terms(c.principal(), c.rate(),
                receipts.lateRate(c), products.find(c.productCode()).terminationFeeRate(), c.startDate(), c.endDate(),
                c.deposit(), vehicleValue, c.unpaidCost()), rows, today);
    }

    private BigDecimal marketValue(Contract c, LocalDate today) {
        LeaseVehicle v = contractMapper.vehicle(c.contractId());
        int months = (int) ChronoUnit.MONTHS.between(c.startDate(), today);
        return gateway.call("중고차 시세사", "반납차량 평가", v.vehicleName(),
                () -> vehicles.marketValue(v.vehicleName(), v.vehiclePrice(), months));
    }

    @Transactional
    public void terminate(long contractId, BigDecimal expectedTotal) {
        Contract c = contracts.lock(contractId);
        Settlement s = settlement(c);
        if (s.total().compareTo(expectedTotal) != 0) {
            throw BusinessException.conflict("정산금이 변경되었습니다. 다시 조회한 뒤 처리하세요.");
        }
        LocalDate today = common.today();
        mapper.insertTermination(contractId, today, s);
        journals.post(contractId, "TERMINATION", "중도해지 정산", terminationEntry(c, s));
        contracts.changeStatus(c, ContractStatus.TERMINATED, "중도해지 정산 완료");
        mapper.closeOverdue(contractId, today);
        contracts.releaseLiens(c);
    }

    private JournalEntry terminationEntry(Contract c, Settlement s) {
        DueAmount due = s.due();
        JournalEntry entry = new JournalEntry().debit(CASH, s.total()).debit(DEPOSIT, s.deposit())
                .debit(RETURNED_VEHICLE, s.vehicleValue()).credit(SUSPENSE, due.cost())
                .credit(LATE_INTEREST, due.late()).credit(FEE, s.fee());
        if (c.productType() != ProductType.OPERATING_LEASE) {
            return ReceiptService.creditInstallment(entry, c.productType(), s.unduePrincipal().add(due.principal()),
                    due.interest().add(s.accruedInterest()));
        }
        // 운용리스: 미납 리스료만 수익이고, 나머지 회수액과 장부금액의 차이는 처분손익이다.
        ReceiptService.creditInstallment(entry, c.productType(), due.principal(), due.interest());
        return removeOperatingAsset(entry, c).disposalDifference();
    }

    /** 운용리스자산, 감가상각누계액, 남은 선수리스료를 장부에서 제거한다. */
    private JournalEntry removeOperatingAsset(JournalEntry entry, Contract c) {
        BigDecimal depreciation = BigDecimal.ZERO;
        BigDecimal prepaidIncome = BigDecimal.ZERO;
        for (ScheduleRow row : contractMapper.schedule(c.contractId())) {
            if (row.recognized()) {
                depreciation = depreciation.add(row.depreciation());
                prepaidIncome = prepaidIncome.add(row.prepaidIncome());
            }
        }
        return entry.debit(ACCUMULATED_DEPRECIATION, depreciation)
                .debit(PREPAID_RENT, c.prepayment().subtract(prepaidIncome))
                .credit(OPERATING_ASSET, c.acquisitionCost());
    }

    @Transactional
    public void mature(long contractId, MaturityInput input) {
        Contract c = contracts.lock(contractId);
        LocalDate today = common.today();
        BusinessException.require(c.productType().lease() && c.status() == ContractStatus.ACTIVE,
                "정상 상태의 리스 계약만 만기 처리할 수 있습니다.");
        BusinessException.require(!today.isBefore(c.endDate()), "아직 만기일이 아닙니다. (만기일 " + c.endDate() + ")");
        BusinessException.require(c.unpaidCost().signum() == 0
                && contractMapper.schedule(contractId).stream().allMatch(ScheduleRow::settled),
                "미납금이 있어 만기 처리를 할 수 없습니다.");
        if (input.option() == MaturityOption.EXTEND) {
            extend(c, input, today);
            return;
        }
        boolean finance = c.productType() == ProductType.FINANCE_LEASE;
        boolean purchase = input.option() == MaturityOption.PURCHASE;
        BigDecimal residual = c.residualValue();
        BigDecimal value = purchase ? residual : marketValue(c, today).min(residual);
        // 가정: 금융리스 반납은 이용자가 잔가 부족분을 보전하고, 운용리스 반납은 회사가 손실을 부담한다.
        BigDecimal payable = purchase ? residual : finance ? residual.subtract(value) : BigDecimal.ZERO;
        BigDecimal settlement = payable.subtract(c.deposit());

        JournalEntry entry = new JournalEntry().debit(CASH, settlement).debit(DEPOSIT, c.deposit());
        if (!purchase) {
            entry.debit(RETURNED_VEHICLE, value);
        }
        if (finance) {
            entry.credit(FINANCE_LEASE, residual);
        } else {
            removeOperatingAsset(entry, c).disposalDifference();
        }
        mapper.insertMaturity(common.nextId(), contractId, input.option().name(), today, value, settlement, 0);
        journals.post(contractId, "MATURITY", purchase ? "만기 인수" : "만기 반납", entry);
        contracts.changeStatus(c, ContractStatus.MATURED, purchase ? "차량 인수" : "차량 반납");
    }

    /** 재리스: 잔존가치를 새 원금으로 보고 회차를 이어 붙인다. */
    private void extend(Contract c, MaturityInput input, LocalDate today) {
        BusinessException.require(input.extendMonths() != null && input.newResidual() != null,
                "재리스 기간과 새 잔존가치가 필요합니다.");
        BusinessException.require(input.newResidual().compareTo(c.residualValue()) < 0,
                "새 잔존가치는 현재 잔존가치보다 작아야 합니다.");
        // 만기 후 늦게 재리스하면 이미 지난 회차가 생기므로 첫 회차 전까지만 허용한다.
        BusinessException.require(today.isBefore(c.startDate().plusMonths(c.termMonths() + 1L)),
                "만기 후 1개월이 지나 재리스할 수 없습니다. 반납 또는 인수로 처리하세요.");
        int months = c.termMonths() + input.extendMonths();
        var plan = ScheduleCalculator.generate(c.repaymentMethod(), c.residualValue(), input.newResidual(), c.rate(),
                input.extendMonths(), c.startDate(), c.termMonths(), common::adjustToBusinessDay);
        execution.saveSchedule(c, plan, c.residualValue().subtract(input.newResidual()), BigDecimal.ZERO);
        contractMapper.updateTerm(c.contractId(), c.startDate(), c.startDate().plusMonths(months), months,
                input.newResidual());
        mapper.insertMaturity(common.nextId(), c.contractId(), MaturityOption.EXTEND.name(), today, c.residualValue(),
                BigDecimal.ZERO, input.extendMonths());
        common.history("CONTRACT", c.contractId(), c.status(), c.status(), "재리스 " + input.extendMonths() + "개월");
    }
}
