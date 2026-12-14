package com.capital.workflow;

import static com.capital.accounting.Account.*;

import com.capital.accounting.Account;
import com.capital.accounting.JournalEntry;
import com.capital.accounting.JournalService;
import com.capital.calculation.Money;
import com.capital.calculation.ScheduleRow;
import com.capital.common.BusinessException;
import com.capital.common.CommonMapper;
import com.capital.contract.Contract;
import com.capital.contract.ContractMapper;
import com.capital.product.ProductType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 수익보정. 결산일까지 벌었지만 아직 청구하지 않은 수익을 미수수익으로 잡고 다음 날 되돌린다.
 * 연체 계약은 회수가 불확실하므로 수익을 앞당겨 잡지 않는다(가정).
 */
@Service
public class AccrualService {
    private final WorkMapper mapper;
    private final ContractMapper contracts;
    private final JournalService journals;
    private final CommonMapper common;

    public AccrualService(WorkMapper mapper, ContractMapper contracts, JournalService journals, CommonMapper common) {
        this.mapper = mapper;
        this.contracts = contracts;
        this.journals = journals;
        this.common = common;
    }

    /** 기준일을 잠가 같은 날 두 번 결산하거나 일마감과 겹치지 않게 한다. */
    @Transactional
    public void run() {
        LocalDate today = common.lockBaseDate();
        if (mapper.countAccrual(today) > 0) {
            throw BusinessException.conflict("오늘 수익보정은 이미 처리했습니다.");
        }
        int count = 0;
        for (long id : mapper.activeContracts()) {
            Contract c = contracts.find(id);
            List<ScheduleRow> rows = contracts.schedule(c.contractId());
            ScheduleRow current = rows.stream().filter(r -> !r.billed(today)).findFirst().orElse(null);
            if (current == null) {
                continue;
            }
            LocalDate from = c.startDate().plusMonths(current.seq() - 1L);
            long days = ChronoUnit.DAYS.between(from, today);
            BigDecimal amount = amount(c, current, from, days);
            if (amount.signum() <= 0) {
                continue;
            }
            mapper.insertAccrual(c.contractId(), today, days, amount);
            journals.post(c.contractId(), "ACCRUAL", "미수수익 " + days + "일분 인식",
                    new JournalEntry().debit(ACCRUED_INCOME, amount).credit(income(c.productType()), amount));
            count++;
        }
        BusinessException.require(count > 0, "오늘 인식할 미수수익이 없습니다.");
    }

    /** 대출·금융리스는 남은 원금의 경과이자, 운용리스는 이번 회차 리스료 중 지난 날짜만큼이다. */
    private static BigDecimal amount(Contract c, ScheduleRow current, LocalDate from, long days) {
        if (days <= 0) {
            return BigDecimal.ZERO;
        }
        if (c.productType() != ProductType.OPERATING_LEASE) {
            return Money.dailyInterest(current.balance().add(current.principal()), c.rate(), days);
        }
        long period = ChronoUnit.DAYS.between(from, current.periodEnd());
        return current.principal().add(current.interest()).multiply(BigDecimal.valueOf(days))
                .divide(BigDecimal.valueOf(period), 0, RoundingMode.DOWN);
    }

    private static Account income(ProductType type) {
        return switch (type) {
            case CORPORATE_LOAN -> LOAN_INTEREST;
            case FINANCE_LEASE -> FINANCE_LEASE_INTEREST;
            case OPERATING_LEASE -> OPERATING_RENT;
        };
    }

    /** 실제 수납 때 수익이 두 번 잡히지 않도록 일마감 첫머리에 전날까지의 미수수익을 되돌린다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void reverseBefore(LocalDate date) {
        for (var a : mapper.openAccruals(date)) {
            Account income = income(contracts.find(a.contractId()).productType());
            journals.post(a.contractId(), "ACCRUAL", a.accrualDate() + " 미수수익 되돌림",
                    new JournalEntry().debit(income, a.amount()).credit(ACCRUED_INCOME, a.amount()));
            mapper.reverseAccrual(a, date);
        }
    }
}
