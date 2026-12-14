package com.capital.external;

import java.math.BigDecimal;

/** 한국신용정보원: 다른 금융회사의 대출·보증 현황. */
public interface CreditInfoClient {
    record DebtReport(BigDecimal totalDebt, BigDecimal annualRepayment, BigDecimal guarantees) {
    }

    DebtReport debts(String idNo);
}
