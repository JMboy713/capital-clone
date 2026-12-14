package com.capital.external;

import com.capital.common.BusinessException;
import org.springframework.http.HttpStatus;

public class ExternalTimeoutException extends BusinessException {
    public ExternalTimeoutException(String institution) {
        super(HttpStatus.GATEWAY_TIMEOUT, institution + " 응답이 지연되고 있습니다. 잠시 후 다시 시도하세요. (가상 장애)");
    }
}
