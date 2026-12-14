package com.capital.external.mock;

import com.capital.external.IdentityClient;
import org.springframework.stereotype.Component;

/** 항상 성공한다. 실제 본인확인이 아니므로 이 상태로 운영하면 안 된다. */
@Component
class MockIdentityClient implements IdentityClient {
    @Override
    public boolean verify(String name, String idNo, String phone) {
        return true;
    }
}
