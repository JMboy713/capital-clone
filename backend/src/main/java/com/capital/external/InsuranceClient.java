package com.capital.external;

/** 보험사·보험개발원: 자동차보험 가입 확인. */
public interface InsuranceClient {
    record Policy(String policyNo, boolean valid) {
    }

    Policy verify(String idNo, String vehicleName);
}
