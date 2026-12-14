package com.capital.application;

import java.math.BigDecimal;

public record LeaseTerms(String vehicleName, String dealerName, BigDecimal vehiclePrice, BigDecimal optionPrice,
        BigDecimal discount, BigDecimal acquisitionTax, BigDecimal acquisitionCost, BigDecimal prepayment,
        BigDecimal deposit, BigDecimal residualValue, BigDecimal quoteRate, BigDecimal quotePayment) {

    /** 리스 이용금액 = 취득원가 - 선납금. 보증금은 원가에서 빼지 않는다. */
    public BigDecimal financedAmount() {
        return acquisitionCost.subtract(prepayment);
    }

    public BigDecimal netPrice() {
        return vehiclePrice.add(optionPrice).subtract(discount);
    }
}
