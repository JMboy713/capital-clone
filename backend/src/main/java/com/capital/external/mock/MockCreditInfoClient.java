package com.capital.external.mock;

import com.capital.external.CreditInfoClient;
import org.springframework.stereotype.Component;

@Component
class MockCreditInfoClient implements CreditInfoClient {
    @Override
    public DebtReport debts(String idNo) {
        MockData.timeoutIf(idNo, "신용정보원");
        boolean business = !idNo.startsWith("V");
        int debt = business ? MockData.between(idNo, "debt", 200, 800) : MockData.between(idNo, "debt", 5, 40);
        return new DebtReport(MockData.millions(debt), MockData.millions(Math.max(1, debt / 10)),
                MockData.millions(business ? MockData.between(idNo, "guarantee", 0, 100) : 0));
    }
}
