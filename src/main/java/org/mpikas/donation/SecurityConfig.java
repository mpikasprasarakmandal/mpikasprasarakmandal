package org.mpikas.donation;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public AdminLoginLockoutFilter adminLoginLockoutFilter(
            AdminLoginAttemptService loginAttemptService,
            AdminLoginIpRateLimitService ipRateLimitService) {

        return new AdminLoginLockoutFilter(
                loginAttemptService,
                ipRateLimitService
        );
    }

    @Bean
    public FilterRegistrationBean<AdminLoginLockoutFilter>
    adminLoginLockoutFilterRegistration(
            AdminLoginLockoutFilter filter) {

        FilterRegistrationBean<AdminLoginLockoutFilter> registration =
                new FilterRegistrationBean<>(filter);

        registration.setEnabled(false);

        return registration;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            AdminLoginLockoutFilter loginLockoutFilter,
            AdminLoginFailureHandler failureHandler,
            AdminLoginSuccessHandler successHandler)
            throws Exception {

        // Load the CSRF token eagerly (not lazily during view rendering),
        // so the session and token exist before the response is committed.
        CsrfTokenRequestAttributeHandler csrfRequestHandler =
                new CsrfTokenRequestAttributeHandler();
        csrfRequestHandler.setCsrfRequestAttributeName(null);

        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/",
                                "/donate",
                                "/forgot-username",
                                "/forgot-password",
                                "/reset-password",
                                "/login",
                                "/error",
                                "/favicon.ico"
                        ).permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .anyRequest().permitAll()
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .failureHandler(failureHandler)
                        .successHandler(successHandler)
                        .permitAll()
                )
                .logout(logout -> logout.permitAll())
                .csrf(csrf -> csrf
                        .csrfTokenRepository(new HttpSessionCsrfTokenRepository())
                        .csrfTokenRequestHandler(csrfRequestHandler)
                )
                .exceptionHandling(exceptions -> exceptions
                        .accessDeniedHandler((request, response, exception) -> {
                            System.err.println(
                                    "SECURITY 403: method=" + request.getMethod()
                                            + ", path=" + request.getRequestURI()
                                            + ", exception="
                                            + exception.getClass().getSimpleName()
                            );

                            response.sendError(403, "Forbidden");
                        })
                );

        http.addFilterBefore(
                loginLockoutFilter,
                UsernamePasswordAuthenticationFilter.class
        );

        return http.build();
    }
}