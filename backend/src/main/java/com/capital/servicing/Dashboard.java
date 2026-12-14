package com.capital.servicing;

import java.math.BigDecimal;
import java.util.List;

public record Dashboard(List<StatusCount> applications, List<StatusCount> contracts, List<Portfolio> portfolios) {
    public record StatusCount(String status, int total) {
    }

    /** 잔액은 실행된 정상·연체 계약의 원금에서 납부 원금을 뺀 금액(리스는 잔존가치 포함). */
    public record Portfolio(String productType, int contractCount, BigDecimal balance, BigDecimal overdueBalance) {
    }
}
