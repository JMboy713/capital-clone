package com.capital.auth;

import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public record LoginUser(Employee employee) implements UserDetails {
    public long id() {
        return employee.employeeId();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + employee.roleCode()));
    }

    @Override
    public String getPassword() {
        return employee.passwordHash();
    }

    @Override
    public String getUsername() {
        return employee.loginId();
    }
}
