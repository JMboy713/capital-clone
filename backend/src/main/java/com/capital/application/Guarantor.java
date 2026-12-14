package com.capital.application;

import java.math.BigDecimal;

public record Guarantor(long guarantorId, String guarantorName, String relation, BigDecimal guaranteeAmount) {
}
