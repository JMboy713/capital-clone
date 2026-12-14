package com.capital.application;

import com.capital.customer.CustomerType;
import com.capital.product.ProductType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.math.BigDecimal;
import java.time.LocalDate;

public record Application(long applicationId, String applicationNo, long customerId, String customerName,
        CustomerType customerType, @JsonIgnore String idNo, String productCode, String productName,
        ProductType productType, ApplicationStatus status, BigDecimal requestAmount, int termMonths,
        Long applicantId, String applicantName, LocalDate applicationDate) {
}
