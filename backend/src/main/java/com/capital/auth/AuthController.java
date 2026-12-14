package com.capital.auth;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {
    public record Me(long employeeId, String loginId, String name, String role, int approvalLevel) {
    }

    @GetMapping("/api/auth/me")
    Me me(@AuthenticationPrincipal LoginUser user) {
        Employee e = user.employee();
        return new Me(e.employeeId(), e.loginId(), e.employeeName(), e.roleCode(), e.approvalLevel());
    }
}
