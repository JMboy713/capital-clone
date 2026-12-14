package com.capital.external;

import java.math.BigDecimal;

/** 법원 등기소: 법인 등기 확인, 담보권 설정과 말소. */
public interface RegistryClient {
    record CorporateRegistry(String registryNo, boolean valid) {
    }

    CorporateRegistry corporate(String idNo);

    String registerLien(String collateral, BigDecimal amount);

    boolean releaseLien(String registrationNo);
}
