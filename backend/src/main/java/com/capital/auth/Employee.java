package com.capital.auth;

public record Employee(long employeeId, String loginId, String passwordHash, String employeeName, String deptCode,
        String roleCode, int approvalLevel) {
}
