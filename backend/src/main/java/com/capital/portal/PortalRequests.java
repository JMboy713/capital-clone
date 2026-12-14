package com.capital.portal;

import com.capital.application.ApplicationRequests.LeaseQuote;
import com.capital.application.LoanQuoteService;
import com.capital.customer.CustomerRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** 고객이 보내는 요청. 고객번호는 받지 않고 항상 로그인 정보에서 가져온다. */
public final class PortalRequests {
    private static final String CONSENT = "신용정보 조회에 동의해야 신청할 수 있습니다";

    private PortalRequests() {
    }

    public record Join(@NotNull @Valid CustomerRequest customer,
            @NotNull @Pattern(regexp = "[a-z0-9]{4,20}", message = "영문 소문자와 숫자 4~20자입니다") String loginId,
            @NotNull @Pattern(regexp = "[\\x21-\\x7E]{8,64}", message = "공백 없는 영문·숫자·기호 8~64자입니다") String password) {
        @Override
        public String toString() {
            return "Join[" + loginId + "]";
        }
    }

    public record LeaseApply(@NotNull @Valid LeaseQuote quote, @AssertTrue(message = CONSENT) boolean creditConsent) {
    }

    public record LoanApply(@NotNull @Valid LoanQuoteService.Input quote, @NotBlank @Size(max = 500) String fundPurpose,
            @AssertTrue(message = CONSENT) boolean creditConsent) {
    }

    public record Sign(@NotBlank @Size(max = 50) String bankName,
            @NotNull @Pattern(regexp = "[0-9-]{6,30}", message = "숫자와 - 로 6자리 이상 입력하세요") String accountNo,
            @AssertTrue(message = "계약 조건에 동의해야 합니다") boolean agreed) {
    }

    public record Payment(@NotNull @Positive @Digits(integer = 13, fraction = 0) BigDecimal expectedAmount,
            @NotBlank @Size(max = 80) String requestKey) {
    }
}
