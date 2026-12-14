package com.capital.product;

import com.capital.common.BusinessException;
import java.math.BigDecimal;

public record Product(String productCode, String productName, ProductType productType, BigDecimal minAmount,
        BigDecimal maxAmount, int minTerm, int maxTerm, BigDecimal terminationFeeRate) {

    public void checkRange(BigDecimal amount, int months) {
        BusinessException.require(amount.compareTo(minAmount) >= 0 && amount.compareTo(maxAmount) <= 0,
                "상품 취급금액 범위를 벗어났습니다. (" + minAmount.toPlainString() + " ~ " + maxAmount.toPlainString() + "원)");
        BusinessException.require(months >= minTerm && months <= maxTerm,
                "상품 취급기간은 " + minTerm + " ~ " + maxTerm + "개월입니다.");
    }
}
