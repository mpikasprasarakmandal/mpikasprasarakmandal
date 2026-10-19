
package org.mpikas.donation;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class DatabaseAdminUserDetailsService
        implements UserDetailsService {

    private final AdminAccountRepository adminAccountRepository;

    public DatabaseAdminUserDetailsService(
            AdminAccountRepository adminAccountRepository) {
        this.adminAccountRepository = adminAccountRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {

        AdminAccount account = adminAccountRepository
                .findByUsername(username)
                .orElseThrow(() ->
                        new UsernameNotFoundException("Invalid credentials"));

        return User.withUsername(account.getUsername())
                .password(account.getPasswordHash())
                .roles("ADMIN")
                .build();
    }
}
