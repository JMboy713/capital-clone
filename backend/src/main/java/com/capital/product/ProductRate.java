package com.capital.product;

import java.math.BigDecimal;

public record ProductRate(String productCode, int gradeFrom, int gradeTo, BigDecimal rate) {
}
