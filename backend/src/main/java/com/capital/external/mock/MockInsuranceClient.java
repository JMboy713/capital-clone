package com.capital.external.mock;

import com.capital.external.InsuranceClient;
import org.springframework.stereotype.Component;

@Component
class MockInsuranceClient implements InsuranceClient {
    @Override
    public Policy verify(String idNo, String vehicleName) {
        MockData.timeoutIf(idNo, "보험개발원");
        return new Policy("INS-" + MockData.between(idNo, vehicleName, 100000, 999999), true);
    }
}
