
package org.mpikas.donation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AdminAccountRepository
        extends JpaRepository<AdminAccount, Long> {

    Optional<AdminAccount> findByUsername(String username);

    Optional<AdminAccount> findByEmailIgnoreCase(String email);
}
