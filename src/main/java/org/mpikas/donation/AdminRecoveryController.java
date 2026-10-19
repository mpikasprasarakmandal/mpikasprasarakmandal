
package org.mpikas.donation;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AdminRecoveryController {

    private final AdminAccountRepository adminAccountRepository;
    private final AdminPasswordResetService passwordResetService;
    private final EmailService emailService;
    private final RateLimitService rateLimitService;

    public AdminRecoveryController(
            AdminAccountRepository adminAccountRepository,
            AdminPasswordResetService passwordResetService,
            EmailService emailService,
            RateLimitService rateLimitService) {
        this.adminAccountRepository = adminAccountRepository;
        this.passwordResetService = passwordResetService;
        this.emailService = emailService;
        this.rateLimitService = rateLimitService;
    }

    @GetMapping("/forgot-username")
    public String forgotUsername() {
        return "forgot-username";
    }

    @PostMapping("/forgot-username")
    public String recoverUsername(
            @RequestParam String email,
            HttpServletRequest request,
            Model model) {

        if (!rateLimitService.isAllowed(
                "username-recovery:" + request.getRemoteAddr(),
                3, 15)) {
            model.addAttribute("message",
                    "Too many requests. Please try again later.");
            return "forgot-username";
        }

        adminAccountRepository.findByEmailIgnoreCase(email.trim())
                .ifPresent(account -> {
                    try {
                        emailService.sendUsernameRecoveryEmail(
                                account.getEmail(), account.getUsername());
                    } catch (Exception exception) {
                        // Keep the response generic.
                    }
                });

        model.addAttribute("message",
                "If an administrator account matches that email, "
                        + "recovery instructions will be sent.");

        return "forgot-username";
    }

    @GetMapping("/forgot-password")
    public String forgotPassword() {
        return "forgot-password";
    }

    @PostMapping("/forgot-password")
    public String recoverPassword(
            @RequestParam String email,
            HttpServletRequest request,
            Model model) {

        if (!rateLimitService.isAllowed(
                "password-recovery:" + request.getRemoteAddr(),
                3, 15)) {
            model.addAttribute("message",
                    "Too many requests. Please try again later.");
            return "forgot-password";
        }

        adminAccountRepository.findByEmailIgnoreCase(email.trim())
                .ifPresent(account -> {
                    try {
                        String token =
                                passwordResetService.createResetToken(
                                        account.getEmail());

                        // Local development URL; replace before deployment.
                        String resetUrl =
                                "http://localhost:8080/reset-password?token="
                                        + token;

                        emailService.sendPasswordResetEmail(
                                account.getEmail(), resetUrl);
                    } catch (Exception exception) {
                        // Keep the response generic.
                    }
                });

        model.addAttribute("message",
                "If an administrator account matches that email, "
                        + "password recovery instructions will be sent.");

        return "forgot-password";
    }

    @GetMapping("/reset-password")
    public String showResetPassword(
            @RequestParam(required = false) String token,
            Model model) {

        if (passwordResetService.isTokenValid(token)) {
            model.addAttribute("token", token);
            model.addAttribute("validToken", true);
        } else {
            model.addAttribute("validToken", false);
            model.addAttribute("error",
                    "This reset link is invalid or expired. "
                            + "Please request a new one.");
        }

        return "reset-password";
    }

    @PostMapping("/reset-password")
    public String resetPassword(
            @RequestParam(required = false) String token,
            @RequestParam String password,
            @RequestParam String confirmPassword,
            Model model,
            RedirectAttributes redirectAttributes) {

        if (!password.equals(confirmPassword)) {
            model.addAttribute("token", token);
            model.addAttribute("validToken",
                    passwordResetService.isTokenValid(token));
            model.addAttribute("error", "Passwords do not match.");
            return "reset-password";
        }

        try {
            passwordResetService.resetPassword(token, password);
            redirectAttributes.addFlashAttribute("resetSuccess",
                    "Your password has been reset successfully. "
                            + "You can now log in with your new password.");
            return "redirect:/reset-password/complete";
        } catch (IllegalArgumentException exception) {
            model.addAttribute("validToken",
                    passwordResetService.isTokenValid(token));
            model.addAttribute("error", exception.getMessage());
            return "reset-password";
        }
    }

    @GetMapping("/reset-password/complete")
    public String resetComplete() {
        return "reset-password-complete";
    }
}
