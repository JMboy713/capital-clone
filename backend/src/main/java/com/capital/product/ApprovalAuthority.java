package com.capital.product;

import java.math.BigDecimal;

public record ApprovalAuthority(int approvalLevel, String levelName, BigDecimal maxAmount) {
}
