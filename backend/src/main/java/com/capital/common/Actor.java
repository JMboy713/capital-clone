package com.capital.common;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** 등록자/변경자 컬럼에 넣을 현재 사용자. 매퍼 XML의 bind에서 호출한다. */
public final class Actor {
    private Actor() {
    }

    public static String id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth == null ? "SYSTEM" : auth.getName();
    }
}
