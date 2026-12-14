package com.capital.screening;

import java.time.LocalDate;

public record Approval(long approvalId, int requiredLevel, String levelName, String decision, String approverName,
        String decisionText, LocalDate decidedDate) {
}
