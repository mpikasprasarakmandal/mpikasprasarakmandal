
package org.mpikas.donation;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class AdminLoginSuccessHandler
        implements AuthenticationSuccessHandler {

    private final AdminLoginAttemptService loginAttemptService;
    private final AdminLoginIpRateLimitService ipRateLimitService;

    public AdminLoginSuccessHandler(
            AdminLoginAttemptService loginAttemptService,
            AdminLoginIpRateLimitService ipRateLimitService) {
        this.loginAttemptService = loginAttemptService;
        this.ipRateLimitService = ipRateLimitService;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication)
            throws IOException, ServletException {

        loginAttemptService.loginSucceeded(authentication.getName());

        ipRateLimitService.loginSucceeded(request.getRemoteAddr());

        response.sendRedirect("/admin/dashboard");
    }
}
