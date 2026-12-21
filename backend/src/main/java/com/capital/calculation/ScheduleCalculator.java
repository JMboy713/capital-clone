package com.capital.calculation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * 대출 상환스케줄과 리스료 스케줄. 리스는 원리금균등에 잔존가치(residual)를 남기는 형태다.
 *
 * <p>대출과 운용리스는 같은 계산기를 쓴다. 차이는 잔존가치 하나뿐이다.
 * <ul>
 *   <li>대출: 잔존가치 = 0. 만기에 잔액이 0이 되도록 원금을 모두 갚는다.</li>
 *   <li>운용리스: 잔존가치 &gt; 0. 만기에 잔존가치만큼은 갚지 않고 남긴다.
 *       고객은 만기에 그 금액으로 차를 인수하거나, 반납하거나, 재리스한다.</li>
 * </ul>
 *
 * <p>금액 처리 규칙 (Money 클래스):
 * <ul>
 *   <li>연이율은 % 단위로 받는다 (예: 6.0 = 연 6%). 월이율 i = 연이율 / 1200.</li>
 *   <li>계산 중간값은 유효숫자 16자리(DECIMAL64)로 유지하고,
 *       최종 금액만 원 미만을 절사(버림)한다. 반올림이 아니다.</li>
 * </ul>
 */
public final class ScheduleCalculator {
    // 인스턴스를 만들 필요가 없는 유틸리티 클래스라 생성자를 막아 둔다.
    private ScheduleCalculator() {
    }

    /**
     * 월 납입액 = (원금 - 잔존가치 / (1+i)^n) x i / (1 - (1+i)^-n), 원 미만 절사.
     *
     * <p>원리금균등(매달 같은 금액을 내는 방식)의 월 납입액을 구한다.
     *
     * <p>공식 풀이:
     * <ol>
     *   <li>잔존가치는 n개월 뒤 만기에 남는 돈이다. 이를 오늘 가치로 할인하면
     *       잔존가치 / (1+i)^n 이 된다.</li>
     *   <li>원금에서 그 현재가치를 뺀 금액이, 매달 납입으로 실제 갚아 나가야 할 부분이다.</li>
     *   <li>이 금액에 연금(annuity) 계수 i / (1 - (1+i)^-n) 을 곱하면 매달 같은 납입액이 나온다.
     *       잔존가치가 0이면 흔히 쓰는 원리금균등 공식과 같다.</li>
     * </ol>
     *
     * <p>예시: 원금 30,000,000원, 잔존가치 9,000,000원, 연 6%, 36개월이면
     * 월 납입액은 683,860원이다. 잔존가치가 0인 대출이라면 912,658원이다.
     * 잔존가치를 남기는 만큼 매달 내는 돈이 줄어든다.
     *
     * @param principal  원금 (리스라면 취득원가에서 선수금 등을 뺀 금융 대상 금액)
     * @param residual   만기에 남길 잔존가치. 대출은 0
     * @param annualRate 연이율(%)
     * @param months     기간(개월)
     * @return 월 납입액 (원 미만 절사)
     */
    public static BigDecimal payment(BigDecimal principal, BigDecimal residual, BigDecimal annualRate, int months) {
        // 월이율 i = 연이율(%) / 1200. 예: 6% -> 0.005
        BigDecimal i = Money.monthlyRate(annualRate);
        if (i.signum() == 0) {
            // 무이자이면 공식의 분모가 0이 되므로, 갚을 금액을 개월 수로 단순히 나눈다.
            return Money.won(principal.subtract(residual).divide(BigDecimal.valueOf(months), Money.MC));
        }
        // 할인계수 = 1 / (1+i)^n. n개월 뒤의 1원이 지금 얼마의 가치인지를 뜻한다.
        // 공식의 (1+i)^-n 과 같은 값이다.
        BigDecimal discount = BigDecimal.ONE.divide(BigDecimal.ONE.add(i).pow(months, Money.MC), Money.MC);
        // 매달 납입으로 갚아야 할 금액의 현재가치 = 원금 - 잔존가치의 현재가치
        BigDecimal present = principal.subtract(residual.multiply(discount, Money.MC));
        // 월 납입액 = 현재가치 x i / (1 - 할인계수). 마지막에 원 미만을 절사한다.
        return Money.won(present.multiply(i, Money.MC).divide(BigDecimal.ONE.subtract(discount), Money.MC));
    }

    /**
     * 새 계약의 상환 스케줄을 만든다. 1회차부터 시작한다 (offset = 0).
     *
     * @param businessDay 응당일을 실제 납입일로 바꾸는 함수.
     *                    응당일이 휴일이면 다음 영업일로 미루는 식으로 쓴다.
     *                    휴일 보정이 필요 없으면 {@code d -> d} 를 넘긴다 (포털 시뮬레이션 등).
     */
    public static List<Installment> generate(RepaymentMethod method, BigDecimal principal, BigDecimal residual,
            BigDecimal annualRate, int months, LocalDate startDate, UnaryOperator<LocalDate> businessDay) {
        return generate(method, principal, residual, annualRate, months, startDate, 0, businessDay);
    }

    /**
     * offset: 이미 지난 회차 수. 재리스로 회차를 이어 붙일 때 사용한다.
     *
     * <p>회차마다 이자, 원금, 납입 후 잔액을 계산해 목록으로 돌려준다.
     *
     * <p>회차별 계산 순서:
     * <ol>
     *   <li>이자 = 직전 잔액 x 월이율 (원 미만 절사)</li>
     *   <li>이번 회차에 갚는 원금을 상환 방식에 따라 정한다 (아래 표)</li>
     *   <li>잔액 = 직전 잔액 - 이번 회차 원금</li>
     * </ol>
     *
     * <p>상환 방식별 원금 (마지막 회차는 방식과 관계없이 "잔액 - 잔존가치"):
     * <ul>
     *   <li>ANNUITY (원리금균등): 월 납입액 - 이자. 매달 내는 총액이 같다.
     *       초반에는 이자 비중이 크고, 뒤로 갈수록 원금 비중이 커진다.</li>
     *   <li>EQUAL_PRINCIPAL (원금균등): (원금 - 잔존가치) / 개월 수.
     *       원금은 매달 같고, 잔액이 줄어드는 만큼 이자와 총 납입액이 점점 줄어든다.</li>
     *   <li>BULLET (만기일시): 원금 0. 매달 이자만 내고, 원금은 마지막 회차에 한꺼번에 갚는다.</li>
     * </ul>
     *
     * <p>예시 (원금 30,000,000원, 잔존가치 9,000,000원, 연 6%, 36개월):
     * <ul>
     *   <li>원리금균등: 1회차 이자 150,000원 + 원금 533,860원 = 683,860원</li>
     *   <li>원금균등: 1회차 이자 150,000원 + 원금 583,333원 = 733,333원</li>
     *   <li>만기일시: 1~35회차 이자 150,000원만, 36회차에 원금 21,000,000원 + 이자</li>
     * </ul>
     *
     * <p>마지막 회차를 따로 처리하는 이유: 매 회차 원 미만을 절사하므로 작은 단수 차이가 쌓인다.
     * 마지막 회차에 "남은 잔액 - 잔존가치"를 모두 갚게 해서, 만기 잔액이 정확히 잔존가치가 되게 맞춘다.
     * 그래서 원리금균등이라도 마지막 회차 납입액은 다른 회차와 몇 원 다를 수 있다.
     *
     * @param method      상환 방식
     * @param principal   원금. 0보다 커야 한다
     * @param residual    잔존가치. 0 이상이고 원금보다 작아야 한다
     * @param annualRate  연이율(%)
     * @param months      이번에 만들 회차 수. 1 이상
     * @param startDate   계약 시작일(기산일). 각 회차의 응당일은 이 날짜에서 개월 수를 더해 구한다
     * @param offset      이미 지난 회차 수. 새 계약은 0.
     *                    재리스라면 원 계약의 회차 수를 넘겨, 회차 번호와 응당일이 원 계약에 이어지게 한다
     * @param businessDay 응당일을 실제 납입일(영업일)로 바꾸는 함수
     * @return 회차 순서대로 정렬된 스케줄
     * @throws IllegalArgumentException 기간이 1 미만, 원금이 0 이하, 잔존가치가 음수이거나 원금 이상일 때
     */
    public static List<Installment> generate(RepaymentMethod method, BigDecimal principal, BigDecimal residual,
            BigDecimal annualRate, int months, LocalDate startDate, int offset, UnaryOperator<LocalDate> businessDay) {
        // 입력 검증: 잔존가치가 원금 이상이면 갚을 원금이 없으므로 스케줄이 성립하지 않는다.
        if (months < 1 || principal.signum() <= 0 || residual.signum() < 0 || residual.compareTo(principal) >= 0) {
            throw new IllegalArgumentException("스케줄 조건이 올바르지 않습니다.");
        }
        // 기간 동안 실제로 상환할 원금 (잔존가치는 만기에 남긴다)
        BigDecimal amortized = principal.subtract(residual);
        // 원리금균등에서 쓰는 월 납입액. 다른 방식에서는 쓰지 않지만 미리 계산해 둔다.
        BigDecimal payment = payment(principal, residual, annualRate, months);
        BigDecimal monthlyRate = Money.monthlyRate(annualRate);
        // 남은 원금. 1회차 직전에는 원금 전체다.
        BigDecimal balance = principal;
        List<Installment> result = new ArrayList<>(months);
        for (int n = 1; n <= months; n++) {
            // 이번 회차 이자 = 직전 잔액 x 월이율, 원 미만 절사.
            // 일수와 관계없이 한 달 이자를 같게 보는 월 단위 계산이다.
            BigDecimal interest = Money.won(balance.multiply(monthlyRate));
            // 이번 회차에 갚는 원금.
            // 마지막 회차는 단수 차이를 정리하려고 "남은 잔액 - 잔존가치"를 모두 갚는다.
            BigDecimal part = n == months ? balance.subtract(residual) : switch (method) {
                // 원리금균등: 고정 납입액에서 이자를 뺀 나머지가 원금
                case ANNUITY -> payment.subtract(interest);
                // 원금균등: 갚을 원금을 개월 수로 나눈 같은 금액 (원 미만 절사)
                case EQUAL_PRINCIPAL -> Money.won(amortized.divide(BigDecimal.valueOf(months), Money.MC));
                // 만기일시: 만기 전에는 원금을 갚지 않는다
                case BULLET -> BigDecimal.ZERO;
            };
            // 납입 후 잔액
            balance = balance.subtract(part);
            // 매번 시작일에서 계산해야 31일 시작 계약의 응당일이 밀리지 않는다.
            // 예: 1월 31일 시작이면 2월 28일, 3월 31일, 4월 30일이 된다.
            // 직전 응당일에 1개월씩 더하면 2월 28일 이후 3월 28일, 4월 28일로 계속 밀린다.
            LocalDate periodEnd = startDate.plusMonths(offset + (long) n);
            // 회차 번호와 응당일은 offset만큼 이어 붙인다.
            // 납입일(dueDate)은 응당일을 영업일로 보정한 날짜다. 이자는 응당일 기준으로 이미 계산했으므로
            // 납입일이 휴일 때문에 미뤄져도 이자는 바뀌지 않는다.
            result.add(new Installment(offset + n, periodEnd, businessDay.apply(periodEnd), part, interest, balance));
        }
        return result;
    }
}
