package com.capital.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;

public record JournalRow(long journalId, long contractId, String contractNo, LocalDate journalDate, String journalType,
        String description, int lineNo, String side, String accountCode, String accountName, BigDecimal amount) {
}
