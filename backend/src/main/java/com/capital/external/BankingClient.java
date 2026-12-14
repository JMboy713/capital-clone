package com.capital.external;

import java.math.BigDecimal;

/** 은행·금융결제원: 계좌 확인, 지급이체, 자동이체 출금. */
public interface BankingClient {
    record Withdrawal(boolean success, String message) {
    }

    boolean verifyAccount(String idNo, String bank, String accountNo);

    String transfer(String payee, BigDecimal amount);

    Withdrawal withdraw(String idNo, BigDecimal amount);
}
