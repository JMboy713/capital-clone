package com.capital.external;

/** 본인확인기관: 이름, 식별번호, 휴대전화 소유자가 같은 사람인지 확인한다. */
public interface IdentityClient {
    boolean verify(String name, String idNo, String phone);
}
