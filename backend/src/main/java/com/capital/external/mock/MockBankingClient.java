package com.capital.external.mock;

import com.capital.external.BankingClient;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class MockBankingClient implements BankingClient {
    @Override
    public boolean verifyAccount(String idNo, String bank, String accountNo) {
        MockData.timeoutIf(idNo, "은행");
        return true;
    }

    @Override
    public String transfer(String payee, BigDecimal amount) {
        return "TX-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
    }

    @Override
    public Withdrawal withdraw(String idNo, BigDecimal amount) {
        MockData.timeoutIf(idNo, "은행");
        return MockData.scenario(idNo) == '5' ? new Withdrawal(false, "잔액부족") : new Withdrawal(true, "정상출금");
    }
}
