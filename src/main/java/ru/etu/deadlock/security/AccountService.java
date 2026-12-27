package ru.etu.deadlock.security;

import java.util.Locale;
import java.util.UUID;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService implements UserDetailsService {
    private final WebAccountRepository accounts;

    public AccountService(WebAccountRepository accounts) { this.accounts = accounts; }

    // A session never retains the password hash. Recreating the same email issues a new version.
    static final class Principal extends User {
        private final UUID version;

        Principal(WebAccount account) {
            super(account.getEmail(), account.getPasswordHash(),
                    AuthorityUtils.createAuthorityList(
                            "ROLE_" + account.getRole()));
            this.version = account.getSessionVersion();
        }
    }

    boolean isCurrent(Principal user) {
        return accounts.existsByEmailAndSessionVersion(user.getUsername(), user.version);
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        WebAccount account = accounts.findById(email.strip().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new UsernameNotFoundException("Unknown account"));
        return new Principal(account);
    }
}
