package com.capital.external;

/** 개인·기업 신용평가사. */
public interface CreditBureauClient {
    record CreditReport(int score, int grade, int overdueCount) {
    }

    CreditReport inquire(String idNo);
}
