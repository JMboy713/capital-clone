package com.capital.external;

import java.time.LocalDateTime;

public record ExternalCallLog(long logId, String institution, String operation, String subject, boolean success,
        String responseSummary, String createdBy, LocalDateTime createdAt) {
}
