package com.capital.calculation;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 스케줄 한 회차. periodEnd는 응당일, dueDate는 휴일을 반영한 실제 납입일, balance는 납입 후 잔액. */
public record Installment(int seq, LocalDate periodEnd, LocalDate dueDate, BigDecimal principal, BigDecimal interest,
        BigDecimal balance) {
    public BigDecimal payment() {
        return principal.add(interest);
    }
}
