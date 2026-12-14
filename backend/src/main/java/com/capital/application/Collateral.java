package com.capital.application;

import java.math.BigDecimal;

public record Collateral(long collateralId, String collateralType, String description, BigDecimal appraisedValue,
        BigDecimal priorLien, String registrationNo, boolean released) {
}
