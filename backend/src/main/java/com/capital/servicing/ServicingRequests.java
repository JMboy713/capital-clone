package com.capital.servicing;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class ServicingRequests {
    private ServicingRequests() {
    }

    /** requestKey: 화면이 입금 건마다 만드는 값. 같은 값이 두 번 오면 중복 수납으로 보고 거부한다. */
    public record ReceiptInput(@NotNull @Positive @Digits(integer = 13, fraction = 0) BigDecimal amount,
            @NotBlank @Size(max = 80) String requestKey) {
    }

    public record CostInput(@NotNull @Positive @Digits(integer = 10, fraction = 0) BigDecimal amount,
            @NotBlank @Size(max = 100) String description) {
    }

    /** 화면에서 확인한 정산금과 처리 시점의 정산금이 다르면 거부한다. */
    public record TerminationInput(@NotNull @Digits(integer = 13, fraction = 0) BigDecimal expectedTotal) {
    }

    public enum MaturityOption {
        RETURN, PURCHASE, EXTEND
    }

    public record MaturityInput(@NotNull MaturityOption option, @Min(6) @Max(36) Integer extendMonths,
            @PositiveOrZero @Digits(integer = 10, fraction = 0) BigDecimal newResidual) {
    }

    public record ClosingInput(@NotNull LocalDate targetDate, boolean autoDebit) {
    }
}
