package com.capital.calculation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 수납 충당. 비용을 먼저 채우고, 오래된 회차부터 연체이자 - 이자 - 원금 순으로 채운다. */
public final class ReceiptAllocator {
    /** seq 0은 회차가 아닌 계약 단위 비용이다. */
    public record Allocation(int seq, AllocationKind kind, BigDecimal amount) {
    }

    /** 회차별 납부 후 남은 연체이자. */
    public record LateBalance(int seq, BigDecimal unpaid) {
    }

    public record Result(List<Allocation> allocations, List<LateBalance> lateBalances, BigDecimal remaining) {
        public BigDecimal sum(AllocationKind kind) {
            return allocations.stream().filter(a -> a.kind() == kind).map(Allocation::amount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }

    private ReceiptAllocator() {
    }

    public static Result allocate(BigDecimal amount, BigDecimal unpaidCost, List<ScheduleRow> rows, LocalDate today,
            BigDecimal lateRate) {
        List<Allocation> allocations = new ArrayList<>();
        List<LateBalance> lateBalances = new ArrayList<>();
        BigDecimal left = take(amount, unpaidCost, 0, AllocationKind.COST, allocations);
        for (ScheduleRow row : rows.stream().sorted(Comparator.comparingInt(ScheduleRow::seq)).toList()) {
            if (left.signum() == 0) {
                break;
            }
            if (row.settled() || !row.billed(today)) {
                continue;
            }
            BigDecimal late = row.lateInterest(today, lateRate);
            BigDecimal before = left;
            left = take(left, late, row.seq(), AllocationKind.LATE, allocations);
            lateBalances.add(new LateBalance(row.seq(), late.subtract(before.subtract(left))));
            left = take(left, row.unpaidInterest(), row.seq(), AllocationKind.INTEREST, allocations);
            left = take(left, row.unpaidPrincipal(), row.seq(), AllocationKind.PRINCIPAL, allocations);
        }
        return new Result(allocations, lateBalances, left);
    }

    private static BigDecimal take(BigDecimal left, BigDecimal due, int seq, AllocationKind kind, List<Allocation> out) {
        BigDecimal used = left.min(due);
        if (used.signum() > 0) {
            out.add(new Allocation(seq, kind, used));
        }
        return left.subtract(used);
    }
}
