package com.capital.external;

import java.math.BigDecimal;

/** 국세청: 사업자 상태, 소득, 재무제표. */
public interface TaxClient {
    enum BusinessStatus {
        ACTIVE, SUSPENDED
    }

    record Financials(int year, BigDecimal sales, BigDecimal operatingProfit, BigDecimal interestExpense,
            BigDecimal totalLiabilities, BigDecimal equity) {
    }

    BusinessStatus businessStatus(String idNo);

    Financials financials(String idNo);

    BigDecimal personalIncome(String idNo);
}
