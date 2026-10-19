
package org.mpikas.donation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AdminPasswordResetTokenRepository
        extends JpaRepository<AdminPasswordResetToken, Long> {

    Optional<AdminPasswordResetToken> findByTokenHash(String tokenHash);

    List<AdminPasswordResetToken> findAllByAdminAccountId(Long adminAccountId);
}
