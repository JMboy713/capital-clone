package com.capital.external;

import com.capital.common.Masking;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/** 모든 외부기관 호출의 공통 관문. 구현체가 실제 연동으로 바뀌어도 로그와 마스킹은 동일하게 적용된다. */
@Component
public class ExternalGateway {
    private final ExternalLogWriter writer;

    ExternalGateway(ExternalLogWriter writer) {
        this.writer = writer;
    }

    /** 식별번호로 조회하는 호출. 로그에는 마스킹된 번호만 남긴다. */
    public <T> T callForPerson(String institution, String operation, String idNo, Supplier<T> call) {
        return call(institution, operation, Masking.tail(idNo), call);
    }

    public <T> T call(String institution, String operation, String subject, Supplier<T> call) {
        try {
            T result = call.get();
            writer.write(institution, operation, subject, true, String.valueOf(result));
            return result;
        } catch (RuntimeException e) {
            writer.write(institution, operation, subject, false, String.valueOf(e.getMessage()));
            throw e;
        }
    }
}
