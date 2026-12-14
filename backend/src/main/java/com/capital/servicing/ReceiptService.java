package com.capital.servicing;

import static com.capital.accounting.Account.*;

import com.capital.accounting.JournalEntry;
import com.capital.accounting.JournalService;
import com.capital.calculation.AllocationKind;
import com.capital.calculation.DueAmount;
import com.capital.calculation.ReceiptAllocator;
import com.capital.calculation.ScheduleRow;
import com.capital.common.BusinessException;
import com.capital.common.CommonService;
import com.capital.contract.Contract;
import com.capital.contract.ContractMapper;
import com.capital.contract.ContractService;
import com.capital.contract.ContractStatus;
import com.capital.product.ProductType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReceiptService {
    private final ContractService contracts;
    private final ContractMapper contractMapper;
    private final ServicingMapper mapper;
    private final JournalService journals;
    private final CommonService common;

    public ReceiptService(ContractService contracts, ContractMapper contractMapper, ServicingMapper mapper,
            JournalService journals, CommonService common) {
        this.contracts = contracts;
        this.contractMapper = contractMapper;
        this.mapper = mapper;
        this.journals = journals;
        this.common = common;
    }

    /** 연체이율 = 약정금리 + 가산금리, 최고금리 이내. */
    public BigDecimal lateRate(Contract c) {
        return c.rate().add(common.parameter("LATE_SPREAD")).min(common.parameter("MAX_RATE"));
    }

    public DueAmount due(Contract c) {
        return DueAmount.of(c.unpaidCost(), contractMapper.schedule(c.contractId()), common.today(), lateRate(c));
    }

    @Transactional
    public void receive(long contractId, BigDecimal amount, String key, String channel) {
        Contract c = contracts.lock(contractId);
        long receiptId = common.nextId();
        LocalDate today = common.today();
        // 중복 요청을 가장 먼저 유일키로 걸러야 "이미 처리된 건"으로 안내된다.
        mapper.insertReceipt(receiptId, contractId, key, today, amount, channel);
        BusinessException.require(c.live(), "정상 또는 연체 상태의 계약만 수납할 수 있습니다.");
        var result = ReceiptAllocator.allocate(amount, c.unpaidCost(), contractMapper.schedule(contractId), today,
                lateRate(c));
        BusinessException.require(result.remaining().signum() == 0,
                "청구액보다 " + result.remaining().toPlainString() + "원 많습니다. 미리 갚으려면 중도해지를 이용하세요.");
        result.allocations().forEach(a -> mapper.insertAllocation(receiptId, a));
        for (var late : result.lateBalances()) {
            contractMapper.pay(contractId, late.seq(), paid(result, late.seq(), AllocationKind.PRINCIPAL),
                    paid(result, late.seq(), AllocationKind.INTEREST), late.unpaid(), today);
        }
        BigDecimal cost = result.sum(AllocationKind.COST);
        if (cost.signum() > 0) {
            contractMapper.addCost(contractId, cost.negate());
        }
        journals.post(contractId, "RECEIPT", "수납", receiptEntry(c, amount, result));
        updateStatusAfterReceipt(c, today);
    }

    private static BigDecimal paid(ReceiptAllocator.Result result, int seq, AllocationKind kind) {
        return result.allocations().stream().filter(a -> a.seq() == seq && a.kind() == kind)
                .map(ReceiptAllocator.Allocation::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static JournalEntry receiptEntry(Contract c, BigDecimal amount, ReceiptAllocator.Result result) {
        JournalEntry entry = new JournalEntry().debit(CASH, amount).credit(SUSPENSE, result.sum(AllocationKind.COST))
                .credit(LATE_INTEREST, result.sum(AllocationKind.LATE));
        return creditInstallment(entry, c.productType(), result.sum(AllocationKind.PRINCIPAL),
                result.sum(AllocationKind.INTEREST));
    }

    /** 같은 "원금+이자"라도 상품에 따라 채권 회수인지 수익인지가 다르다. */
    static JournalEntry creditInstallment(JournalEntry entry, ProductType type, BigDecimal principal,
            BigDecimal interest) {
        return switch (type) {
            case CORPORATE_LOAN -> entry.credit(LOAN, principal).credit(LOAN_INTEREST, interest);
            case FINANCE_LEASE -> entry.credit(FINANCE_LEASE, principal).credit(FINANCE_LEASE_INTEREST, interest);
            case OPERATING_LEASE -> entry.credit(OPERATING_RENT, principal.add(interest));
        };
    }

    private void updateStatusAfterReceipt(Contract c, LocalDate today) {
        List<ScheduleRow> rows = contractMapper.schedule(c.contractId());
        if (c.status() == ContractStatus.OVERDUE
                && rows.stream().noneMatch(r -> r.dueDate().isBefore(today) && !r.settled())) {
            contracts.changeStatus(c, ContractStatus.ACTIVE, "연체 해소");
            mapper.closeOverdue(c.contractId(), today);
        }
        Contract latest = contracts.get(c.contractId());
        // 리스는 전 회차를 내도 차량 처리(반납·인수·재리스)가 남아 있으므로 자동 종결하지 않는다.
        if (!c.productType().lease() && latest.status() == ContractStatus.ACTIVE
                && latest.unpaidCost().signum() == 0 && rows.stream().allMatch(ScheduleRow::settled)) {
            contracts.changeStatus(latest, ContractStatus.MATURED, "전액 상환");
            contracts.releaseLiens(latest);
        }
    }

    /** 독촉·법적절차 비용을 회사가 먼저 내고 고객에게 청구한다. */
    @Transactional
    public void addCost(long contractId, BigDecimal amount, String description) {
        Contract c = contracts.lock(contractId);
        BusinessException.require(c.live(), "정상 또는 연체 상태의 계약만 비용을 등록할 수 있습니다.");
        contractMapper.addCost(contractId, amount);
        journals.post(contractId, "COST", description, new JournalEntry().debit(SUSPENSE, amount).credit(CASH, amount));
    }
}
