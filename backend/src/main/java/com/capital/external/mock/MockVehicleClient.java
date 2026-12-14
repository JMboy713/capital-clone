package com.capital.external.mock;

import com.capital.external.VehicleClient;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

@Component
class MockVehicleClient implements VehicleClient {
    /** 매년 약 16%씩 가치가 떨어진다고 가정하고 만원 단위로 절사한다. */
    @Override
    public BigDecimal marketValue(String vehicleName, BigDecimal newPrice, int monthsUsed) {
        BigDecimal factor = BigDecimal.valueOf(Math.pow(0.84, monthsUsed / 12.0));
        return newPrice.multiply(factor).setScale(-4, RoundingMode.DOWN).setScale(0);
    }

    @Override
    public Registration register(String vehicleName) {
        int serial = ThreadLocalRandom.current().nextInt(1000, 10000);
        return new Registration("000가" + serial,
                "MOCK" + UUID.randomUUID().toString().replace("-", "").substring(0, 13).toUpperCase());
    }
}
