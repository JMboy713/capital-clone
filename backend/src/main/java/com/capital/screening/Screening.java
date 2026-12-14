package com.capital.screening;

import java.math.BigDecimal;

public record Screening(long applicationId, long screenerId, int creditScore, int creditGrade, int overdueCount,
        String businessStatus, BigDecimal annualIncome, BigDecimal otherDebt, BigDecimal debtRatio,
        BigDecimal interestCoverage, BigDecimal ltv, BigDecimal repaymentBurden, BigDecimal marketResidual,
        Opinion recommendation, String reasons, BigDecimal suggestedLimit, BigDecimal suggestedRate, Opinion opinion,
        String opinionText, BigDecimal approvedAmount, BigDecimal approvedRate) {
}
