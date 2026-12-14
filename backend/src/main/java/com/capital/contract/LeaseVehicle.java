package com.capital.contract;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LeaseVehicle(String vehicleName, String dealerName, BigDecimal vehiclePrice, String plateNo,
        String chassisNo, String insurancePolicyNo, LocalDate registeredDate) {
}
