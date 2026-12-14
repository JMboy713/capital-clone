package com.capital.external.mock;

import com.capital.external.ExternalTimeoutException;
import java.math.BigDecimal;
import java.util.Random;

/**
 * 가상 식별번호 끝자리로 시나리오를 정한다.
 * 0~4 정상, 5 정상이지만 자동이체 잔액부족, 6 저신용, 7 타사 연체, 8 휴업, 9 응답지연.
 */
final class MockData {
    private static final BigDecimal MILLION = BigDecimal.valueOf(1_000_000);

    private MockData() {
    }

    static char scenario(String idNo) {
        return idNo.charAt(idNo.length() - 1);
    }

    static void timeoutIf(String idNo, String institution) {
        if (scenario(idNo) == '9') {
            throw new ExternalTimeoutException(institution);
        }
    }

    /** 같은 고객과 항목이면 항상 같은 값이 나온다. */
    static int between(String idNo, String item, int min, int max) {
        return min + new Random((idNo + item).hashCode()).nextInt(max - min + 1);
    }

    static BigDecimal millions(long value) {
        return MILLION.multiply(BigDecimal.valueOf(value));
    }
}
