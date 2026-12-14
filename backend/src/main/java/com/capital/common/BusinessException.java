package com.capital.common;

import org.springframework.http.HttpStatus;

/** 업무 규칙 위반. 메시지는 사용자 화면에 그대로 보여 준다. */
public class BusinessException extends RuntimeException {
    private final HttpStatus status;

    public BusinessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public BusinessException(String message) {
        this(HttpStatus.UNPROCESSABLE_CONTENT, message);
    }

    public static BusinessException notFound(String target) {
        return new BusinessException(HttpStatus.NOT_FOUND, target + " 정보를 찾을 수 없습니다.");
    }

    public static BusinessException conflict(String message) {
        return new BusinessException(HttpStatus.CONFLICT, message);
    }

    public static void require(boolean condition, String message) {
        if (!condition) {
            throw new BusinessException(message);
        }
    }

    public HttpStatus status() {
        return status;
    }
}
