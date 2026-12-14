package com.capital.servicing;

import static com.capital.accounting.Account.*;

import com.capital.accounting.JournalEntry;
import com.capital.accounting.JournalService;
import com.capital.asset.AssetService;
import com.capital.calculation.Installment;
import com.capital.calculation.Money;
import com.capital.common.BusinessException;
import com.capital.common.CommonService;
import com.capital.common.StatusTransition;
import com.capital.contract.Contract;
import com.capital.contract.ContractMapper;
import com.capital.contract.ContractService;
import com.capital.contract.ContractStatus;
import com.capital.contract.LeaseVehicle;
import com.capital.external.BankingClient;
import com.capital.external.ExternalGateway;
import com.capital.external.InsuranceClient;
import com.capital.external.VehicleClient;
import com.capital.product.ProductType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 대출 실행(차주 지급)과 리스 실행(판매사 지급, 차량등록, 리스개시). */
@Service
public class ExecutionService {
    private final ContractService contracts;
    private final ContractMapper contractMapper;
    private final ServicingMapper mapper;
    private final JournalService journals;
    private final CommonService common;
    private final ExternalGateway gateway;
    private final BankingClient bank;
    private final InsuranceClient insurance;
    private final VehicleClient vehicles;
    private final AssetService assets;

    public ExecutionService(ContractService contracts, ContractMapper contractMapper, ServicingMapper mapper,
            JournalService journals, CommonService common, ExternalGateway gateway, BankingClient bank,
            InsuranceClient insurance, VehicleClient vehicles, AssetService assets) {
        this.contracts = contracts;
        this.contractMapper = contractMapper;
        this.mapper = mapper;
        this.journals = journals;
        this.common = common;
        this.gateway = gateway;
        this.bank = bank;
        this.insurance = insurance;
        this.vehicles = vehicles;
        this.assets = assets;
    }

    @Transactional
    public void execute(long contractId) {
        Contract c = contracts.lock(contractId);
        StatusTransition.check(c.status(), ContractStatus.ACTIVE);
        BusinessException.require(c.status() == ContractStatus.SIGNED, "실행대기 상태의 계약만 실행할 수 있습니다.");
        boolean lease = c.productType().lease();
        BigDecimal advance = lease ? assets.deliveredAdvance(contractId) : BigDecimal.ZERO;
        LocalDate today = common.today();
        boolean verified = gateway.callForPerson("은행", "계좌 확인", c.idNo(),
                () -> bank.verifyAccount(c.idNo(), c.bankName(), c.accountNo()));
        BusinessException.require(verified, "계좌 명의를 확인할 수 없습니다.");

        LeaseVehicle vehicle = lease ? contractMapper.vehicle(contractId) : null;
        InsuranceClient.Policy policy = null;
        if (lease) {
            policy = gateway.callForPerson("보험개발원", "자동차보험 확인", c.idNo(),
                    () -> insurance.verify(c.idNo(), vehicle.vehicleName()));
            BusinessException.require(policy.valid(), "자동차보험 가입이 확인되지 않습니다.");
        }

        List<Installment> plan = contracts.plan(c, today);
        saveSchedule(c, plan, c.acquisitionCost().subtract(c.residualValue()), c.prepayment());
        contractMapper.updateTerm(contractId, today, today.plusMonths(c.termMonths()), c.termMonths(),
                c.residualValue());

        // 금전이 나가는 호출은 검증과 스케줄 저장이 끝난 뒤에 한다.
        String payee = lease ? vehicle.dealerName() : c.customerName();
        // 리스는 취득원가에서 발주 때 낸 선급금을 뺀 잔금만 지급한다.
        BigDecimal amount = lease ? c.acquisitionCost().subtract(advance) : c.principal();
        String txNo = gateway.call("은행", lease ? "차량 잔금 지급" : "대출금 지급", payee, () -> bank.transfer(payee, amount));
        mapper.insertDisbursement(contractId, payee, amount, today, txNo);
        if (lease) {
            var registration = gateway.call("자동차 등록기관", "신규 등록", vehicle.vehicleName(),
                    () -> vehicles.register(vehicle.vehicleName()));
            contractMapper.registerVehicle(contractId, registration.plateNo(), registration.chassisNo(),
                    policy.policyNo(), today);
        }
        journals.post(contractId, "DISBURSE", lease ? "리스 실행" : "대출 실행", executionEntry(c, advance));
        contracts.changeStatus(c, ContractStatus.ACTIVE, lease ? "차량 인도 및 리스 개시" : "대출금 지급");
    }

    private JournalEntry executionEntry(Contract c, BigDecimal advance) {
        JournalEntry entry = new JournalEntry();
        return switch (c.productType()) {
            case CORPORATE_LOAN -> entry.debit(LOAN, c.principal()).credit(CASH, c.principal());
            // 선납금과 보증금은 실행일에 고객에게서 받는 것으로 가정한다.
            case FINANCE_LEASE -> entry.debit(FINANCE_LEASE, c.principal())
                    .debit(CASH, c.prepayment().add(c.deposit()))
                    .credit(ADVANCE, advance).credit(CASH, c.acquisitionCost().subtract(advance))
                    .credit(DEPOSIT, c.deposit());
            case OPERATING_LEASE -> entry.debit(OPERATING_ASSET, c.acquisitionCost())
                    .debit(CASH, c.prepayment().add(c.deposit()))
                    .credit(ADVANCE, advance).credit(CASH, c.acquisitionCost().subtract(advance))
                    .credit(PREPAID_RENT, c.prepayment())
                    .credit(DEPOSIT, c.deposit());
        };
    }

    /** 운용리스는 회차마다 인식할 감가상각비와 선수리스료 수익을 함께 저장한다. */
    void saveSchedule(Contract c, List<Installment> plan, BigDecimal depreciable, BigDecimal prepaid) {
        boolean operating = c.productType() == ProductType.OPERATING_LEASE;
        for (int n = 1; n <= plan.size(); n++) {
            contractMapper.insertInstallment(c.contractId(), plan.get(n - 1),
                    operating ? Money.share(depreciable, n, plan.size()) : BigDecimal.ZERO,
                    operating ? Money.share(prepaid, n, plan.size()) : BigDecimal.ZERO);
        }
    }
}
