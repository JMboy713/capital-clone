package com.capital.external;

import java.math.BigDecimal;

/** 자동차 등록기관과 중고차 시세사. */
public interface VehicleClient {
    record Registration(String plateNo, String chassisNo) {
    }

    BigDecimal marketValue(String vehicleName, BigDecimal newPrice, int monthsUsed);

    Registration register(String vehicleName);
}
