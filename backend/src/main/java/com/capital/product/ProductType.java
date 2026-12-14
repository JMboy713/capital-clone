package com.capital.product;

public enum ProductType {
    CORPORATE_LOAN, FINANCE_LEASE, OPERATING_LEASE;

    public boolean lease() {
        return this != CORPORATE_LOAN;
    }
}
