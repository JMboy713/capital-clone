package com.capital.customer;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** 실제 주민번호·사업자번호가 들어오지 않도록 가상번호 형식만 받는다. */
public record CustomerRequest(@NotNull CustomerType customerType, @NotBlank @Size(max = 100) String customerName,
        @NotNull @Pattern(regexp = "V\\d{9}|999\\d{7}", message = "가상 식별번호는 개인 V+숫자 9자리, 사업자 999+숫자 7자리입니다") String idNo,
        @Pattern(regexp = "[0-9-]{0,20}") String phone, @Size(max = 200) String address,
        @Size(max = 50) String ceoName, @Size(max = 100) String industry, LocalDate establishedDate) {

    @AssertTrue(message = "고객유형과 가상 식별번호 형식이 맞지 않습니다")
    public boolean isIdTypeValid() {
        return customerType == null || idNo == null || (customerType == CustomerType.INDIVIDUAL) == idNo.startsWith("V");
    }

    @AssertTrue(message = "사업자는 대표자명이 필요합니다")
    public boolean isCeoValid() {
        return customerType == null || customerType == CustomerType.INDIVIDUAL
                || (ceoName != null && !ceoName.isBlank());
    }
}
