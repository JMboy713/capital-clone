package com.capital.application;

import com.capital.calculation.RepaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public final class ApplicationRequests {
    private ApplicationRequests() {
    }

    public record CollateralInput(@NotNull @Pattern(regexp = "REAL_ESTATE|MACHINERY|DEPOSIT") String collateralType,
            @NotBlank @Size(max = 200) String description,
            @NotNull @Positive @Digits(integer = 13, fraction = 0) BigDecimal appraisedValue,
            @NotNull @PositiveOrZero @Digits(integer = 13, fraction = 0) BigDecimal priorLien) {
    }

    public record GuarantorInput(@NotBlank @Size(max = 50) String guarantorName,
            @NotBlank @Size(max = 50) String relation,
            @NotNull @Positive @Digits(integer = 13, fraction = 0) BigDecimal guaranteeAmount) {
    }

    public record Corporate(@NotNull Long customerId, @NotBlank String productCode,
            @NotNull @Positive @Digits(integer = 13, fraction = 0) BigDecimal requestAmount,
            @Min(1) @Max(120) int termMonths, @NotBlank @Size(max = 500) String fundPurpose,
            @NotNull RepaymentMethod repaymentMethod, @NotNull @Size(max = 20) List<@Valid CollateralInput> collaterals,
            @NotNull @Size(max = 20) List<@Valid GuarantorInput> guarantors) {
    }

    /** 리스 견적 조건. 세금, 취득원가, 리스료는 서버가 계산한다. */
    public record LeaseQuote(@NotBlank String productCode, @NotBlank @Size(max = 100) String vehicleName,
            @NotBlank @Size(max = 100) String dealerName,
            @NotNull @Positive @Digits(integer = 10, fraction = 0) BigDecimal vehiclePrice,
            @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 0) BigDecimal optionPrice,
            @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 0) BigDecimal discount,
            @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 0) BigDecimal prepayment,
            @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 0) BigDecimal deposit,
            @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 0) BigDecimal residualValue,
            @Min(1) @Max(120) int termMonths) {
    }

    public record Lease(@NotNull Long customerId, @NotNull @Valid LeaseQuote quote) {
    }
}
