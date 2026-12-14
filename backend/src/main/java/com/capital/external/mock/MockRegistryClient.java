package com.capital.external.mock;

import com.capital.external.RegistryClient;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class MockRegistryClient implements RegistryClient {
    @Override
    public CorporateRegistry corporate(String idNo) {
        MockData.timeoutIf(idNo, "등기소");
        return new CorporateRegistry("가상등기-" + MockData.between(idNo, "registry", 100000, 999999), true);
    }

    @Override
    public String registerLien(String collateral, BigDecimal amount) {
        return "LIEN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    @Override
    public boolean releaseLien(String registrationNo) {
        return true;
    }
}
