package ru.etu.deadlock.security;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.etu.deadlock.service.CrudOperations;

@Service
@Transactional(readOnly = true)
public class AccountManagement {
    private final WebAccountRepository accounts;
    private final PasswordEncoder passwords;

    public AccountManagement(WebAccountRepository accounts, PasswordEncoder passwords) {
        this.accounts = accounts;
        this.passwords = passwords;
    }

    public Page<WebAccount> list(int page, int size) {
        return accounts.findAll(CrudOperations.pageRequest(page, size, "email"));
    }

    public WebAccount get(String email) {
        return accounts.findById(email.strip().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private WebAccount reader(String email) {
        WebAccount account = get(email);
        if (!"USER".equals(account.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator is managed outside the API");
        }
        return account;
    }

    private String hash(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password exceeds byte limit");
        }
        return passwords.encode(password);
    }

    @Transactional
    public WebAccount create(String email, String password) {
        String key = email.strip().toLowerCase(Locale.ROOT);
        if (accounts.existsById(key)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        return accounts.saveAndFlush(new WebAccount(key, hash(password), "USER"));
    }

    @Transactional
    public WebAccount reset(String email, String password) {
        WebAccount account = reader(email);
        account.resetPassword(hash(password));
        return account;
    }

    @Transactional
    public void delete(String email) {
        accounts.delete(reader(email));
    }
}
