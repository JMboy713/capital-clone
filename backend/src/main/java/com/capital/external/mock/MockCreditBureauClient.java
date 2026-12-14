package com.capital.external.mock;

import com.capital.external.CreditBureauClient;
import org.springframework.stereotype.Component;

@Component
class MockCreditBureauClient implements CreditBureauClient {
    @Override
    public CreditReport inquire(String idNo) {
        MockData.timeoutIf(idNo, "신용평가사");
        int grade = MockData.scenario(idNo) == '6' ? 8 : MockData.between(idNo, "grade", 2, 5);
        int score = 1000 - grade * 70 + MockData.between(idNo, "score", 0, 40);
        return new CreditReport(score, grade, MockData.scenario(idNo) == '7' ? 2 : 0);
    }
}
