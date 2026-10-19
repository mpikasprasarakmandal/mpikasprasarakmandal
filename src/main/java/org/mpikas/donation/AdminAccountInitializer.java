
package org.mpikas.donation;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class AdminAccountInitializer {

    @Bean
    CommandLineRunner initializeAdminAccount(
            AdminAccountRepository repository,
            PasswordEncoder passwordEncoder,
            @Value("${ADMIN_USERNAME}") String username,
            @Value("${ADMIN_PASSWORD}") String password,
            @Value("${MAIL_USERNAME}") String email) {

        return args -> {
            if (username == null || username.isBlank()) {
                throw new IllegalStateException(
                        "ADMIN_USERNAME must be configured.");
            }

            if (password == null || password.length() < 8) {
                throw new IllegalStateException(
                        "ADMIN_PASSWORD must contain at least 8 characters.");
            }

            if (email == null || email.isBlank()) {
                throw new IllegalStateException(
                        "MAIL_USERNAME must be configured.");
            }

            if (repository.findByUsername(username).isEmpty()) {
                AdminAccount account = new AdminAccount(
                        username,
                        passwordEncoder.encode(password),
                        email.trim()
                );

                repository.save(account);
            }
        };
    }
}
