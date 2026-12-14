package com.capital.portal;

import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public record CustomerUser(CustomerAccount account) implements UserDetails {
    public long customerId() {
        return account.customerId();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    @Override
    public String getPassword() {
        return account.passwordHash();
    }

    /** 처리자 기록에 남는 이름. 고객이 정한 아이디는 직원 아이디와 겹칠 수 있어 고객번호를 쓴다. */
    @Override
    public String getUsername() {
        return account.customerNo();
    }
}
