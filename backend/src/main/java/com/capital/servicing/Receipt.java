package com.capital.servicing;

import java.math.BigDecimal;
import java.time.LocalDate;

/** 수납과 충당 내역을 한 줄씩 펼친 조회 결과. */
public record Receipt(long receiptId, LocalDate receiptDate, BigDecimal amount, String channel, int seq, String kind,
        BigDecimal allocatedAmount) {
}
