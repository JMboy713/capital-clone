package com.capital.consulting;

import java.math.BigDecimal;
import java.time.LocalDate;

/** applicationId는 신청으로 이어진 상담에만 있다. */
public record Consultation(long consultationId, String consultationNo, long customerId, String customerName,
        LocalDate consultDate, String productCode, String productName, String vehicleName, String dealerName,
        BigDecimal vehiclePrice, BigDecimal optionPrice, BigDecimal discount, BigDecimal prepayment,
        BigDecimal deposit, BigDecimal residualValue, int termMonths, BigDecimal quoteRate, BigDecimal quotePayment,
        String memo, Long applicationId, String createdBy) {
}
