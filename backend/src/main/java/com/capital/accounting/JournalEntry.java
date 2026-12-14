package com.capital.accounting;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 전표 한 장을 만드는 빌더. 0원은 버리고, 음수는 반대 변으로 옮긴다. */
public final class JournalEntry {
    public enum Side {
        DEBIT, CREDIT
    }

    public record Line(Side side, Account account, BigDecimal amount) {
    }

    private final List<Line> lines = new ArrayList<>();

    public JournalEntry debit(Account account, BigDecimal amount) {
        return add(Side.DEBIT, account, amount);
    }

    public JournalEntry credit(Account account, BigDecimal amount) {
        return add(Side.CREDIT, account, amount);
    }

    private JournalEntry add(Side side, Account account, BigDecimal amount) {
        if (amount.signum() > 0) {
            lines.add(new Line(side, account, amount));
        } else if (amount.signum() < 0) {
            lines.add(new Line(side == Side.DEBIT ? Side.CREDIT : Side.DEBIT, account, amount.negate()));
        }
        return this;
    }

    /** 장부금액과 회수액의 차이를 처분손익으로 맞춘다. 운용리스 자산을 정리할 때만 쓴다. */
    public JournalEntry disposalDifference() {
        BigDecimal difference = difference();
        return difference.signum() >= 0 ? credit(Account.DISPOSAL_GAIN, difference)
                : debit(Account.DISPOSAL_LOSS, difference.negate());
    }

    /** 차변 합계 - 대변 합계 */
    public BigDecimal difference() {
        return lines.stream().map(l -> l.side() == Side.DEBIT ? l.amount() : l.amount().negate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public List<Line> lines() {
        return List.copyOf(lines);
    }
}
