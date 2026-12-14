package com.capital.calculation;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 중도해지 정산금 = 미도래 원금 + 미납금 + 경과이자 + 수수료 - 보증금 - 반납차량 평가액.
 * 리스의 미도래 원금에는 잔존가치가 포함된다. 결과가 음수면 고객에게 돌려줄 금액이다.
 */
public final class TerminationCalculator {
    public record Terms(BigDecimal principal, BigDecimal rate, BigDecimal lateRate, BigDecimal feeRate,
            LocalDate startDate, LocalDate endDate, BigDecimal deposit, BigDecimal vehicleValue,
            BigDecimal unpaidCost) {
    }

    public record Settlement(BigDecimal unduePrincipal, DueAmount due, BigDecimal accruedInterest, BigDecimal fee,
            BigDecimal deposit, BigDecimal vehicleValue) {
        @JsonProperty
        public BigDecimal total() {
            return unduePrincipal.add(due.total()).add(accruedInterest).add(fee).subtract(deposit)
                    .subtract(vehicleValue);
        }
    }

    private TerminationCalculator() {
    }

    public static Settlement calculate(Terms t, List<ScheduleRow> rows, LocalDate today) {
        BigDecimal billedPrincipal = BigDecimal.ZERO;
        LocalDate accruedFrom = t.startDate();
        for (ScheduleRow row : rows) {
            if (row.billed(today)) {
                billedPrincipal = billedPrincipal.add(row.principal());
                accruedFrom = row.periodEnd().isAfter(accruedFrom) ? row.periodEnd() : accruedFrom;
            }
        }
        BigDecimal undue = t.principal().subtract(billedPrincipal);
        BigDecimal accrued = Money.dailyInterest(undue, t.rate(), ChronoUnit.DAYS.between(accruedFrom, today));
        long remaining = Math.max(0, ChronoUnit.DAYS.between(today, t.endDate()));
        long total = ChronoUnit.DAYS.between(t.startDate(), t.endDate());
        // 수수료는 남은 기간에 비례해 줄어든다.
        BigDecimal fee = undue.multiply(t.feeRate()).multiply(BigDecimal.valueOf(remaining))
                .divide(BigDecimal.valueOf(100 * total), 0, RoundingMode.DOWN);
        return new Settlement(undue, DueAmount.of(t.unpaidCost(), rows, today, t.lateRate()), accrued, fee,
                t.deposit(), t.vehicleValue());
    }
}
