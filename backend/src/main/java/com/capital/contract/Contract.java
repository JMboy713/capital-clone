package com.capital.contract;

import com.capital.calculation.RepaymentMethod;
import com.capital.common.Masking;
import com.capital.product.ProductType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;

public record Contract(long contractId, String contractNo, long applicationId, long customerId, String customerName,
        @JsonIgnore String idNo, String productCode, String productName, ProductType productType,
        ContractStatus status, BigDecimal principal, BigDecimal rate, int termMonths,
        RepaymentMethod repaymentMethod, BigDecimal residualValue, BigDecimal deposit, BigDecimal prepayment,
        BigDecimal acquisitionCost, String bankName, @JsonIgnore String accountNo, LocalDate contractDate,
        LocalDate startDate, LocalDate endDate, BigDecimal unpaidCost, BigDecimal paidPrincipal) {

    @JsonProperty
    public String maskedAccountNo() {
        return Masking.tail(accountNo);
    }

    public boolean live() {
        return status == ContractStatus.ACTIVE || status == ContractStatus.OVERDUE;
    }
}
