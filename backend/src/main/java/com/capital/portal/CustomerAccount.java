package com.capital.portal;

public record CustomerAccount(long customerId, String loginId, String passwordHash, String customerNo,
        String customerName, String customerType) {
}
