package com.capital.auth;

import com.capital.portal.CustomerAccount;
import com.capital.portal.CustomerAccountMapper;
import com.capital.portal.CustomerUser;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;

/**
 * 고객(/api/my)과 직원(그 외)의 로그인과 권한을 분리한다.
 * 세션은 하나이므로 같은 브라우저에서 다른 쪽으로 로그인하면 앞의 로그인은 풀린다.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    private static final String[] STAFF = {"SALES", "SCREENER", "APPROVER", "OPERATIONS", "ADMIN"};

    @Bean
    @Order(1)
    SecurityFilterChain customerSecurity(HttpSecurity http, CustomerAccountMapper accounts, PasswordEncoder encoder)
            throws Exception {
        UserDetailsService customers = loginId -> {
            CustomerAccount account = accounts.findByLoginId(loginId);
            if (account == null) {
                throw new UsernameNotFoundException("고객 없음");
            }
            return new CustomerUser(account);
        };
        http.securityMatcher("/api/my/**").authorizeHttpRequests(a -> a
                .requestMatchers("/api/my/auth/login", "/api/my/auth/join", "/api/my/public/**").permitAll()
                .anyRequest().hasRole("CUSTOMER"));
        return common(http, "/api/my/auth", customers, encoder);
    }

    @Bean
    @Order(2)
    SecurityFilterChain staffSecurity(HttpSecurity http, UserDetailsService employees, PasswordEncoder encoder)
            throws Exception {
        http.authorizeHttpRequests(a -> a
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers("/api/auth/login", "/actuator/health").permitAll()
                .anyRequest().hasAnyRole(STAFF));
        return common(http, "/api/auth", employees, encoder);
    }

    private static SecurityFilterChain common(HttpSecurity http, String authPath, UserDetailsService users,
            PasswordEncoder encoder) throws Exception {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(encoder);
        return http
                // 상위 인증관리자로 넘어가지 않게 직접 지정해, 직원 계정이 고객 로그인에서 통하지 않도록 한다.
                .authenticationManager(new ProviderManager(provider))
                .csrf(c -> c.spa())
                .formLogin(f -> f.loginProcessingUrl(authPath + "/login")
                        .successHandler((request, response, auth) -> response.setStatus(204))
                        .failureHandler((request, response, e) -> response.setStatus(401)))
                .logout(l -> l.logoutUrl(authPath + "/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(EmployeeMapper mapper) {
        return loginId -> {
            Employee employee = mapper.findByLoginId(loginId);
            if (employee == null) {
                throw new UsernameNotFoundException("직원 없음");
            }
            return new LoginUser(employee);
        };
    }
}
