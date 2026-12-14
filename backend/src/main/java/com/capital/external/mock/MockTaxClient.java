package com.capital.external.mock;

import com.capital.external.TaxClient;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

@Component
class MockTaxClient implements TaxClient {
    @Override
    public BusinessStatus businessStatus(String idNo) {
        MockData.timeoutIf(idNo, "국세청");
        return MockData.scenario(idNo) == '8' ? BusinessStatus.SUSPENDED : BusinessStatus.ACTIVE;
    }

    @Override
    public Financials financials(String idNo) {
        MockData.timeoutIf(idNo, "국세청");
        long sales = MockData.between(idNo, "sales", 3000, 9000);
        long profit = sales * MockData.between(idNo, "margin", 6, 12) / 100;
        long equity = sales * MockData.between(idNo, "equity", 30, 50) / 100;
        long liabilities = equity * MockData.between(idNo, "leverage", 80, 220) / 100;
        long interest = Math.max(1, profit * 100 / MockData.between(idNo, "coverage", 200, 600));
        return new Financials(2025, MockData.millions(sales), MockData.millions(profit), MockData.millions(interest),
                MockData.millions(liabilities), MockData.millions(equity));
    }

    @Override
    public BigDecimal personalIncome(String idNo) {
        MockData.timeoutIf(idNo, "국세청");
        return MockData.millions(MockData.between(idNo, "income", 48, 95));
    }
}
