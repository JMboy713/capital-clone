package com.capital.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 로컬 학습용 가상 직원. local 프로필에서만 생성된다. */
@Component
@Profile("local")
public class DemoEmployees implements ApplicationRunner {
    private final EmployeeMapper mapper;
    private final PasswordEncoder encoder;
    private final String password;

    public DemoEmployees(EmployeeMapper mapper, PasswordEncoder encoder,
            @Value("${DEMO_PASSWORD:capital1!}") String password) {
        this.mapper = mapper;
        this.encoder = encoder;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        add(1, "sales1", "영업담당", "SALES", "SALES", 0);
        add(2, "screen1", "심사담당", "CREDIT", "SCREENER", 0);
        add(3, "approve1", "심사팀장", "CREDIT", "APPROVER", 1);
        add(4, "approve2", "심사본부장", "MGMT", "APPROVER", 2);
        add(5, "approve3", "여신위원장", "MGMT", "APPROVER", 3);
        add(6, "ops1", "운영담당", "OPS", "OPERATIONS", 0);
        add(7, "admin", "관리자", "IT", "ADMIN", 0);
    }

    private void add(long id, String loginId, String name, String dept, String role, int level) {
        if (mapper.findByLoginId(loginId) == null) {
            mapper.insert(new Employee(id, loginId, encoder.encode(password), name, dept, role, level));
        }
    }
}
