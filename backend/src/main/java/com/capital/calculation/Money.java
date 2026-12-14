package com.capital.calculation;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** 원 미만 절사 규칙과 이율 환산. 이율은 모두 연 %로 받는다. */
public final class Money {
    static final MathContext MC = MathContext.DECIMAL64;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private Money() {
    }

    public static BigDecimal won(BigDecimal value) {
        return value.setScale(0, RoundingMode.DOWN);
    }

    static BigDecimal monthlyRate(BigDecimal annualPercent) {
        return annualPercent.divide(BigDecimal.valueOf(1200), MC);
    }

    public static BigDecimal percentOf(BigDecimal amount, BigDecimal percent) {
        return won(amount.multiply(percent).divide(HUNDRED, MC));
    }

    /** 일할 이자 = 원금 x 연이율 x 일수 / 365 */
    public static BigDecimal dailyInterest(BigDecimal amount, BigDecimal annualPercent, long days) {
        if (days <= 0) {
            return BigDecimal.ZERO;
        }
        return won(amount.multiply(annualPercent).multiply(BigDecimal.valueOf(days))
                .divide(BigDecimal.valueOf(36500), MC));
    }

    /** 총액을 count회로 나눌 때 index(1부터)번째 금액. 단수차이는 자연히 뒤 회차로 이월되고 합계는 항상 총액이다. */
    public static BigDecimal share(BigDecimal total, int index, int count) {
        return cumulative(total, index, count).subtract(cumulative(total, index - 1, count));
    }

    private static BigDecimal cumulative(BigDecimal total, int index, int count) {
        return total.multiply(BigDecimal.valueOf(index)).divide(BigDecimal.valueOf(count), 0, RoundingMode.DOWN);
    }
}
