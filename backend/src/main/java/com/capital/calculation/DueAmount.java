package com.capital.calculation;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 기준일 현재 청구액. */
public record DueAmount(BigDecimal cost, BigDecimal late, BigDecimal interest, BigDecimal principal) {

    public static DueAmount of(BigDecimal unpaidCost, List<ScheduleRow> rows, LocalDate today, BigDecimal lateRate) {
        BigDecimal late = BigDecimal.ZERO;
        BigDecimal interest = BigDecimal.ZERO;
        BigDecimal principal = BigDecimal.ZERO;
        for (ScheduleRow row : rows) {
            if (row.billed(today)) {
                late = late.add(row.lateInterest(today, lateRate));
                interest = interest.add(row.unpaidInterest());
                principal = principal.add(row.unpaidPrincipal());
            }
        }
        return new DueAmount(unpaidCost, late, interest, principal);
    }

    @JsonProperty
    public BigDecimal total() {
        return cost.add(late).add(interest).add(principal);
    }
}
