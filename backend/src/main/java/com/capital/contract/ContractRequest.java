package com.capital.contract;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ContractRequest(@NotNull Long applicationId, @NotBlank @Size(max = 50) String bankName,
        @NotNull @Pattern(regexp = "[0-9-]{6,30}", message = "숫자와 - 로 6자리 이상 입력하세요") String accountNo,
        boolean conditionsConfirmed) {
}
