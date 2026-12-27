package ru.etu.deadlock.security;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AccountBootstrap implements ApplicationRunner {
    private final WebAccountRepository accounts;
    private final Environment env;
    private final PasswordEncoder passwords;

    public AccountBootstrap(WebAccountRepository accounts, Environment env, PasswordEncoder passwords) {
        this.accounts = accounts;
        this.env = env;
        this.passwords = passwords;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed("admin", "ADMIN");
        seed("reader", "USER");
    }

    private void seed(String type, String role) {
        String email = env.getProperty("deadlock.bootstrap." + type + ".email", "").strip().toLowerCase(Locale.ROOT);
        String password = env.getProperty("deadlock.bootstrap." + type + ".password", "");
        if (email.isBlank() && password.isEmpty()) return;
        if (email.length() > 254 || !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")
                || password.isBlank() || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Set a valid bootstrap email and a 12-to-72-byte password for " + type);
        }
        // Never overwrite an existing account's password or expand its permissions.
        accounts.findById(email).ifPresentOrElse(account -> {
            if (!role.equals(account.getRole()))
                throw new IllegalStateException("Bootstrap email already exists with a different role");
        }, () -> accounts.save(new WebAccount(email, passwords.encode(password), role)));
    }
}
