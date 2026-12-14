package com.capital.calculation;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CalculationTest {
    private static final LocalDate START = LocalDate.of(2026, 1, 31);

    private static BigDecimal won(long v) {
        return BigDecimal.valueOf(v);
    }

    private static List<Installment> schedule(RepaymentMethod m, long principal, long residual, String rate, int n) {
        return ScheduleCalculator.generate(m, won(principal), won(residual), new BigDecimal(rate), n, START,
                UnaryOperator.identity());
    }

    private static ScheduleRow row(Installment i) {
        return new ScheduleRow(i.seq(), i.periodEnd(), i.dueDate(), i.principal(), i.interest(), i.balance(),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, i.dueDate(), BigDecimal.ZERO, BigDecimal.ZERO, false);
    }

    @ParameterizedTest
    @CsvSource({"ANNUITY,100000000,0,7.5,36", "EQUAL_PRINCIPAL,100000001,0,8.5,36", "BULLET,50000000,0,6.5,12",
            "ANNUITY,52345678,20000000,7.2,48", "ANNUITY,10000000,0,0,7"})
    void 원금합계와_마지막잔액이_맞는다(RepaymentMethod m, long principal, long residual, String rate, int n) {
        List<Installment> rows = schedule(m, principal, residual, rate, n);
        assertEquals(n, rows.size());
        assertEquals(won(principal - residual),
                rows.stream().map(Installment::principal).reduce(BigDecimal.ZERO, BigDecimal::add));
        assertEquals(0, rows.get(n - 1).balance().compareTo(won(residual)));
        assertTrue(rows.stream().allMatch(r -> r.principal().signum() >= 0 && r.interest().signum() >= 0));
    }

    @Test
    void 원리금균등_월납입액은_공식값과_같다() {
        // 1억원, 연 12%(월 1%), 12개월: 1억 x 0.01 / (1 - 1.01^-12) = 8,884,878.67...
        assertEquals(won(8_884_878), ScheduleCalculator.payment(won(100_000_000), BigDecimal.ZERO, won(12), 12));
        List<Installment> rows = schedule(RepaymentMethod.ANNUITY, 100_000_000, 0, "12", 12);
        assertEquals(won(1_000_000), rows.get(0).interest());
        // 단수차이는 마지막 회차에서만 조정된다
        assertTrue(rows.get(11).payment().subtract(won(8_884_878)).abs().intValue() < 20);
    }

    @Test
    void 잔존가치가_크면_월리스료가_낮아진다() {
        BigDecimal none = ScheduleCalculator.payment(won(50_000_000), BigDecimal.ZERO, won(7), 36);
        BigDecimal some = ScheduleCalculator.payment(won(50_000_000), won(20_000_000), won(7), 36);
        assertTrue(some.compareTo(none) < 0);
    }

    @Test
    void 말일_시작_계약의_응당일은_밀리지_않는다() {
        List<Installment> rows = schedule(RepaymentMethod.ANNUITY, 10_000_000, 0, "6", 3);
        assertEquals(List.of(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31), LocalDate.of(2026, 4, 30)),
                rows.stream().map(Installment::periodEnd).toList());
    }

    @Test
    void 나눈_금액의_합은_총액이다() {
        BigDecimal sum = BigDecimal.ZERO;
        for (int i = 1; i <= 7; i++) {
            sum = sum.add(Money.share(won(1_000_000), i, 7));
        }
        assertEquals(won(1_000_000), sum);
    }

    @Test
    void 연체이자는_납입일_다음날부터_일할계산한다() {
        ScheduleRow r = row(schedule(RepaymentMethod.ANNUITY, 100_000_000, 0, "12", 12).get(0));
        assertEquals(0, r.lateInterest(r.dueDate(), won(15)).signum());
        // 8,884,878 x 15% x 10 / 365 = 36,513.2...
        assertEquals(won(36_513), r.lateInterest(r.dueDate().plusDays(10), won(15)));
    }

    @Test
    void 수납은_비용_연체이자_이자_원금_순으로_충당한다() {
        ScheduleRow r = row(schedule(RepaymentMethod.ANNUITY, 100_000_000, 0, "12", 12).get(0));
        LocalDate today = r.dueDate().plusDays(10);
        var result = ReceiptAllocator.allocate(won(1_100_000), won(50_000), List.of(r), today, won(15));
        assertEquals(won(50_000), result.sum(AllocationKind.COST));
        assertEquals(won(36_513), result.sum(AllocationKind.LATE));
        assertEquals(won(1_000_000), result.sum(AllocationKind.INTEREST));
        assertEquals(won(13_487), result.sum(AllocationKind.PRINCIPAL));
        assertEquals(0, result.remaining().signum());
    }

    @Test
    void 청구액을_넘는_입금은_남는_금액으로_돌려준다() {
        ScheduleRow r = row(schedule(RepaymentMethod.ANNUITY, 100_000_000, 0, "12", 12).get(0));
        var result = ReceiptAllocator.allocate(won(9_000_000), BigDecimal.ZERO, List.of(r), r.dueDate(), won(15));
        assertEquals(won(9_000_000 - 8_884_878), result.remaining());
    }

    @Test
    void 대출_중도상환금을_계산한다() {
        List<ScheduleRow> rows = schedule(RepaymentMethod.BULLET, 100_000_000, 0, "7.3", 12).stream()
                .map(CalculationTest::row).toList();
        // 첫 응당일 전 10일째: 경과이자 = 1억 x 7.3% x 10 / 365 = 200,000
        var s = TerminationCalculator.calculate(new TerminationCalculator.Terms(won(100_000_000),
                new BigDecimal("7.3"), won(10), new BigDecimal("1.5"), START, START.plusYears(1), BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO), rows, START.plusDays(10));
        assertEquals(won(200_000), s.accruedInterest());
        assertEquals(won(1_458_904), s.fee()); // 1억 x 1.5% x 355 / 365
        assertEquals(won(101_658_904), s.total());
    }

    @Test
    void 리스_해지정산은_보증금과_차량가액을_차감하고_환급도_가능하다() {
        List<ScheduleRow> rows = schedule(RepaymentMethod.ANNUITY, 30_000_000, 10_000_000, "7", 24).stream()
                .map(CalculationTest::row).toList();
        var s = TerminationCalculator.calculate(new TerminationCalculator.Terms(won(30_000_000), won(7), won(10),
                BigDecimal.ZERO, START, START.plusYears(2), won(5_000_000), won(28_000_000), BigDecimal.ZERO), rows,
                START);
        assertEquals(won(-3_000_000), s.total());
    }
}
