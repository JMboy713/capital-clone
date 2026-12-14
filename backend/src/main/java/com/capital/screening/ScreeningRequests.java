package com.capital.screening;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public final class ScreeningRequests {
    private ScreeningRequests() {
    }

    /** 부결이면 금액과 금리는 무시한다. */
    public record OpinionInput(@NotNull Opinion opinion, @NotBlank @Size(max = 1000) String text,
            @Positive @Digits(integer = 13, fraction = 0) BigDecimal approvedAmount,
            @Positive @Digits(integer = 2, fraction = 6) BigDecimal approvedRate) {
    }

    public record Decision(@NotNull Boolean approved, @NotBlank @Size(max = 1000) String text) {
    }
}
