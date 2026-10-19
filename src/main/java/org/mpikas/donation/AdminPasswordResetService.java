
package org.mpikas.donation;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AdminPasswordResetService {

    private final AdminAccountRepository adminAccountRepository;
    private final AdminPasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();

    public AdminPasswordResetService(
            AdminAccountRepository adminAccountRepository,
            AdminPasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder) {
        this.adminAccountRepository = adminAccountRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public String createResetToken(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email is required.");
        }

        AdminAccount account = adminAccountRepository
                .findByEmailIgnoreCase(email.trim())
                .orElseThrow(() ->
                        new IllegalArgumentException("Account not found"));

        // Invalidate all previously issued, unused reset tokens.
        for (AdminPasswordResetToken oldToken :
                tokenRepository.findAllByAdminAccountId(account.getId())) {
            if (oldToken.getUsedAt() == null) {
                oldToken.markAsUsed();
            }
        }

        // Generate a cryptographically secure random token.
        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);

        String rawToken = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        // Store only the hash of the token.
        String tokenHash = sha256(rawToken);

        AdminPasswordResetToken token =
                new AdminPasswordResetToken(
                        account.getId(),
                        tokenHash,
                        Instant.now().plus(15, ChronoUnit.MINUTES));

        tokenRepository.save(token);

        // The raw token is returned only to construct the emailed reset link.
        return rawToken;
    }

    @Transactional(readOnly = true)
    public boolean isTokenValid(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return false;
        }

        return tokenRepository.findByTokenHash(sha256(rawToken))
                .filter(token -> token.getUsedAt() == null)
                .filter(token -> token.getExpiresAt()
                        .isAfter(Instant.now()))
                .isPresent();
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid or expired reset link.");
        }

        if (newPassword == null
                || newPassword.length() < 12
                || newPassword.length() > 128) {
            throw new IllegalArgumentException(
                    "Password must contain between 12 and 128 characters.");
        }

        AdminPasswordResetToken token = tokenRepository
                .findByTokenHash(sha256(rawToken))
                .filter(savedToken -> savedToken.getUsedAt() == null)
                .filter(savedToken -> savedToken.getExpiresAt()
                        .isAfter(Instant.now()))
                .orElseThrow(() -> new IllegalArgumentException(
                        "Invalid or expired reset link."));

        AdminAccount account = adminAccountRepository
                .findById(token.getAdminAccountId())
                .orElseThrow(() -> new IllegalArgumentException(
                        "Administrator account not found."));

        // Change the password using the configured password encoder.
        account.setPasswordHash(passwordEncoder.encode(newPassword));

        // Invalidate this token and every other unused token for this account.
        for (AdminPasswordResetToken otherToken :
                tokenRepository.findAllByAdminAccountId(account.getId())) {
            if (otherToken.getUsedAt() == null) {
                otherToken.markAsUsed();
            }
        }
    }

    private String sha256(String value) {
        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    value.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 is not available.", exception);
        }
    }
}
