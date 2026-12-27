package ru.etu.deadlock.security;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import ru.etu.deadlock.domain.PersistableRow;

@Entity
@Table(name = "web_accounts")
public class WebAccount extends PersistableRow<String> {
    @Column(name = "session_version", nullable = false)
    private UUID sessionVersion = UUID.randomUUID();

    @Override
    public String getId() { return email; }

    public UUID getSessionVersion() { return sessionVersion; }

    void resetPassword(String hash) {
        this.passwordHash = hash;
        this.sessionVersion = UUID.randomUUID();
    }

    @Id
    @Column(length = 254, nullable = false)
    private String email;
    @Column(name = "password_hash", length = 100, nullable = false)
    private String passwordHash;
    @Column(name = "app_role", updatable = false, length = 12, nullable = false)
    private String role;

    protected WebAccount() {}

    public WebAccount(String email, String passwordHash, String role) {
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public String getEmail() { return email; }

    public String getPasswordHash() { return passwordHash; }

    public String getRole() { return role; }
}
