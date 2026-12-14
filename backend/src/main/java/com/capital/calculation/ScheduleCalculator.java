package com.capital.calculation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/** 대출 상환스케줄과 리스료 스케줄. 리스는 원리금균등에 잔존가치(residual)를 남기는 형태다. */
public final class ScheduleCalculator {
    private ScheduleCalculator() {
    }

    /**
     * 월 납입액 = (원금 - 잔존가치 / (1+i)^n) x i / (1 - (1+i)^-n), 원 미만 절사.
     */
    public static BigDecimal payment(BigDecimal principal, BigDecimal residual, BigDecimal annualRate, int months) {
        BigDecimal i = Money.monthlyRate(annualRate);
        if (i.signum() == 0) {
            return Money.won(principal.subtract(residual).divide(BigDecimal.valueOf(months), Money.MC));
        }
        BigDecimal discount = BigDecimal.ONE.divide(BigDecimal.ONE.add(i).pow(months, Money.MC), Money.MC);
        BigDecimal present = principal.subtract(residual.multiply(discount, Money.MC));
        return Money.won(present.multiply(i, Money.MC).divide(BigDecimal.ONE.subtract(discount), Money.MC));
    }

    public static List<Installment> generate(RepaymentMethod method, BigDecimal principal, BigDecimal residual,
            BigDecimal annualRate, int months, LocalDate startDate, UnaryOperator<LocalDate> businessDay) {
        return generate(method, principal, residual, annualRate, months, startDate, 0, businessDay);
    }

    /** offset: 이미 지난 회차 수. 재리스로 회차를 이어 붙일 때 사용한다. */
    public static List<Installment> generate(RepaymentMethod method, BigDecimal principal, BigDecimal residual,
            BigDecimal annualRate, int months, LocalDate startDate, int offset, UnaryOperator<LocalDate> businessDay) {
        if (months < 1 || principal.signum() <= 0 || residual.signum() < 0 || residual.compareTo(principal) >= 0) {
            throw new IllegalArgumentException("스케줄 조건이 올바르지 않습니다.");
        }
        BigDecimal amortized = principal.subtract(residual);
        BigDecimal payment = payment(principal, residual, annualRate, months);
        BigDecimal monthlyRate = Money.monthlyRate(annualRate);
        BigDecimal balance = principal;
        List<Installment> result = new ArrayList<>(months);
        for (int n = 1; n <= months; n++) {
            BigDecimal interest = Money.won(balance.multiply(monthlyRate));
            BigDecimal part = n == months ? balance.subtract(residual) : switch (method) {
                case ANNUITY -> payment.subtract(interest);
                case EQUAL_PRINCIPAL -> Money.won(amortized.divide(BigDecimal.valueOf(months), Money.MC));
                case BULLET -> BigDecimal.ZERO;
            };
            balance = balance.subtract(part);
            // 매번 시작일에서 계산해야 31일 시작 계약의 응당일이 밀리지 않는다.
            LocalDate periodEnd = startDate.plusMonths(offset + (long) n);
            result.add(new Installment(offset + n, periodEnd, businessDay.apply(periodEnd), part, interest, balance));
        }
        return result;
    }
}
