package com.capital.calculation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** DB에 저장된 회차와 수납 진행 상태. */
public record ScheduleRow(int seq, LocalDate periodEnd, LocalDate dueDate, BigDecimal principal, BigDecimal interest,
        BigDecimal balance, BigDecimal paidPrincipal, BigDecimal paidInterest, BigDecimal lateUnpaid,
        LocalDate lateBaseDate, BigDecimal depreciation, BigDecimal prepaidIncome, boolean recognized) {

    public BigDecimal unpaidPrincipal() {
        return principal.subtract(paidPrincipal);
    }

    public BigDecimal unpaidInterest() {
        return interest.subtract(paidInterest);
    }

    public boolean settled() {
        return unpaidPrincipal().signum() == 0 && unpaidInterest().signum() == 0 && lateUnpaid.signum() == 0;
    }

    /** 응당일이 지나 청구 대상이 된 회차인지. */
    public boolean billed(LocalDate today) {
        return !periodEnd.isAfter(today);
    }

    /** 미납 연체이자 + 마지막 정산일 이후 새로 생긴 연체이자. */
    public BigDecimal lateInterest(LocalDate today, BigDecimal lateRate) {
        long days = ChronoUnit.DAYS.between(lateBaseDate, today);
        return lateUnpaid.add(Money.dailyInterest(unpaidPrincipal().add(unpaidInterest()), lateRate, days));
    }
}
