package com.capital.asset;

import static com.capital.accounting.Account.*;

import com.capital.accounting.JournalEntry;
import com.capital.accounting.JournalService;
import com.capital.asset.AssetRecords.PurchaseOrder;
import com.capital.asset.AssetRecords.ReturnedVehicle;
import com.capital.asset.AssetRequests.Bearer;
import com.capital.asset.AssetRequests.DisposalInput;
import com.capital.asset.AssetRequests.ExpenseInput;
import com.capital.asset.AssetRequests.ExpenseKind;
import com.capital.asset.AssetRequests.OrderInput;
import com.capital.common.BusinessException;
import com.capital.common.CommonService;
import com.capital.contract.Contract;
import com.capital.contract.ContractMapper;
import com.capital.contract.ContractService;
import com.capital.contract.ContractStatus;
import com.capital.contract.LeaseVehicle;
import com.capital.external.BankingClient;
import com.capital.external.ExternalGateway;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 리스 물건의 한평생: 발주와 선급, 인수 검수, 보유 중 비용, 반납 후 매각. */
@Service
public class AssetService {
    private final AssetMapper mapper;
    private final ContractService contracts;
    private final ContractMapper contractMapper;
    private final JournalService journals;
    private final CommonService common;
    private final ExternalGateway gateway;
    private final BankingClient bank;

    public AssetService(AssetMapper mapper, ContractService contracts, ContractMapper contractMapper,
            JournalService journals, CommonService common, ExternalGateway gateway, BankingClient bank) {
        this.mapper = mapper;
        this.contracts = contracts;
        this.contractMapper = contractMapper;
        this.journals = journals;
        this.common = common;
        this.gateway = gateway;
        this.bank = bank;
    }

    private Contract lockLease(long contractId) {
        Contract c = contracts.lock(contractId);
        BusinessException.require(c.productType().lease(), "리스 계약만 처리할 수 있습니다.");
        return c;
    }

    /** 판매사에 차량을 주문한다. 계약금을 먼저 주면 차량을 받을 때까지 선급자산으로 둔다. */
    @Transactional
    public void order(long contractId, OrderInput input) {
        Contract c = lockLease(contractId);
        BusinessException.require(c.status() == ContractStatus.SIGNED, "실행 전 계약만 발주할 수 있습니다.");
        BusinessException.require(mapper.order(contractId) == null, "이미 발주한 계약입니다.");
        LocalDate today = common.today();
        BusinessException.require(!input.expectedDate().isBefore(today), "인도예정일은 오늘 이후여야 합니다.");
        LeaseVehicle vehicle = contractMapper.vehicle(contractId);
        BigDecimal advance = input.advanceAmount();
        BusinessException.require(advance.compareTo(vehicle.vehiclePrice()) < 0, "선급금은 차량대금보다 작아야 합니다.");
        String txNo = advance.signum() == 0 ? null : gateway.call("은행", "차량 선급금 지급", vehicle.dealerName(),
                () -> bank.transfer(vehicle.dealerName(), advance));
        mapper.insertOrder(contractId, common.businessNo("PO", contractId), today, input.expectedDate(), advance, txNo);
        journals.post(contractId, "ADVANCE", "차량 선급금 지급",
                new JournalEntry().debit(ADVANCE, advance).credit(CASH, advance));
    }

    /** 받은 차량이 주문과 같은지 확인한다. 검수가 끝나야 리스를 실행할 수 있다. */
    @Transactional
    public void inspect(long contractId, String note) {
        lockLease(contractId);
        BusinessException.require(mapper.order(contractId) != null, "발주한 차량이 없습니다.");
        if (mapper.deliver(contractId, common.today(), note) != 1) {
            throw BusinessException.conflict("이미 인수 검수를 마쳤습니다.");
        }
    }

    /** 리스 실행 전에 부르며, 이미 지급한 선급금을 돌려준다. */
    public BigDecimal deliveredAdvance(long contractId) {
        PurchaseOrder order = mapper.order(contractId);
        BusinessException.require(order != null && order.deliveredDate() != null,
                "차량 발주와 인수 검수를 마쳐야 실행할 수 있습니다.");
        return order.advanceAmount();
    }

    /** 회사 부담이면 비용으로 처리하고, 고객 부담이면 대신 낸 뒤 고객에게 청구한다. */
    @Transactional
    public void expense(long contractId, ExpenseInput input) {
        Contract c = lockLease(contractId);
        BusinessException.require(c.live(), "이용 중인 리스의 비용만 등록할 수 있습니다.");
        BusinessException.require(input.kind() != ExpenseKind.COMMISSION || input.bearer() == Bearer.COMPANY,
                "영업수수료는 고객에게 청구할 수 없습니다.");
        String txNo = gateway.call("은행", "물건관리 비용 지급", input.payee(),
                () -> bank.transfer(input.payee(), input.amount()));
        mapper.insertExpense(common.nextId(), contractId, common.today(), input, txNo);
        JournalEntry entry = new JournalEntry();
        if (input.bearer() == Bearer.CUSTOMER) {
            contractMapper.addCost(contractId, input.amount());
            entry.debit(SUSPENSE, input.amount());
        } else {
            entry.debit(input.kind() == ExpenseKind.COMMISSION ? COMMISSION_EXPENSE : ASSET_COST, input.amount());
        }
        journals.post(contractId, "ASSET", input.description(), entry.credit(CASH, input.amount()));
    }

    /** 반납차량을 판다. 판 값과 장부금액의 차이가 처분손익이다. */
    @Transactional
    public void dispose(long contractId, DisposalInput input) {
        lockLease(contractId);
        ReturnedVehicle v = mapper.returnedVehicle(contractId);
        BusinessException.require(v != null, "반납된 차량이 없습니다.");
        if (v.disposalDate() != null) {
            throw BusinessException.conflict("이미 매각한 차량입니다.");
        }
        mapper.insertDisposal(contractId, common.today(), input.buyer(), v.bookValue(), input.salePrice());
        journals.post(contractId, "DISPOSAL", "반납차량 매각", new JournalEntry().debit(CASH, input.salePrice())
                .credit(RETURNED_VEHICLE, v.bookValue()).disposalDifference());
    }
}
