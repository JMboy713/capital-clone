package com.capital.common;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record StatusHistory(String fromStatus, String toStatus, String reason, LocalDate baseDate, String createdBy,
        LocalDateTime createdAt) {
}
