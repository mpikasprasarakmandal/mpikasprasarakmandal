
package org.mpikas.donation;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class AdminLoginLockoutFilter extends OncePerRequestFilter {

    private final AdminLoginAttemptService loginAttemptService;
    private final AdminLoginIpRateLimitService ipRateLimitService;

    public AdminLoginLockoutFilter(
            AdminLoginAttemptService loginAttemptService,
            AdminLoginIpRateLimitService ipRateLimitService) {
        this.loginAttemptService = loginAttemptService;
        this.ipRateLimitService = ipRateLimitService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        boolean loginRequest =
                "POST".equalsIgnoreCase(request.getMethod())
                        && "/login".equals(request.getServletPath());

        if (loginRequest) {
            String username = request.getParameter("username");
            String ipAddress = request.getRemoteAddr();

            if (ipRateLimitService.isBlocked(ipAddress)) {
                response.sendRedirect("/login?ipLocked");
                return;
            }

            if (loginAttemptService.isBlocked(username)) {
                response.sendRedirect("/login?locked");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
