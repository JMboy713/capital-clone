package com.capital.asset;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class AssetRequests {
    private AssetRequests() {
    }

    public record OrderInput(@NotNull LocalDate expectedDate,
            @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 0) BigDecimal advanceAmount) {
    }

    public record InspectionInput(@NotBlank @Size(max = 500) String note) {
    }

    public enum ExpenseKind {
        COMMISSION, MAINTENANCE, INSURANCE, TAX, FINE
    }

    public enum Bearer {
        COMPANY, CUSTOMER
    }

    public record ExpenseInput(@NotNull ExpenseKind kind, @NotNull Bearer bearer,
            @NotBlank @Size(max = 100) String payee,
            @NotNull @Positive @Digits(integer = 10, fraction = 0) BigDecimal amount,
            @NotBlank @Size(max = 200) String description, @NotBlank @Size(max = 80) String requestKey) {
    }

    public record DisposalInput(@NotBlank @Size(max = 100) String buyer,
            @NotNull @Positive @Digits(integer = 10, fraction = 0) BigDecimal salePrice) {
    }
}
