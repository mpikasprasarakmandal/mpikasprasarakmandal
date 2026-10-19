
package org.mpikas.donation;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class AdminLoginFailureHandler
        implements AuthenticationFailureHandler {

    private final AdminLoginAttemptService loginAttemptService;
    private final AdminLoginIpRateLimitService ipRateLimitService;

    public AdminLoginFailureHandler(
            AdminLoginAttemptService loginAttemptService,
            AdminLoginIpRateLimitService ipRateLimitService) {
        this.loginAttemptService = loginAttemptService;
        this.ipRateLimitService = ipRateLimitService;
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception)
            throws IOException, ServletException {

        String username = request.getParameter("username");
        String ipAddress = request.getRemoteAddr();

        // Record the failed login attempt for both limits.
        loginAttemptService.loginFailed(username);
        ipRateLimitService.loginFailed(ipAddress);

        // Show the relevant lockout message.
        if (ipRateLimitService.isBlocked(ipAddress)) {
            response.sendRedirect("/login?ipLocked");
        } else if (loginAttemptService.isBlocked(username)) {
            response.sendRedirect("/login?locked");
        } else {
            response.sendRedirect("/login?error");
        }
    }
}
