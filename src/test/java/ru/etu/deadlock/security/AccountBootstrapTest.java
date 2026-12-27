package ru.etu.deadlock.security;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountBootstrapTest {
    private final MockEnvironment env = new MockEnvironment();
    private final WebAccountRepository accounts = mock(WebAccountRepository.class);
    private final PasswordEncoder passwords = mock(PasswordEncoder.class);
    private final AccountBootstrap bootstrap = new AccountBootstrap(accounts, env, passwords);

    @Test
    void absentCredentialsDoNothing() {
        bootstrap.run(null);
        verifyNoInteractions(accounts, passwords);
    }

    @Test
    void invalidCredentialsFailBeforeWriting() {
        env.setProperty("deadlock.bootstrap.admin.email", "admin@fixture.invalid");
        for (String password : new String[]{"", "short", "я".repeat(37), " ".repeat(20)}) {
            env.setProperty("deadlock.bootstrap.admin.password", password);
            assertThrows(IllegalStateException.class, () -> bootstrap.run(null));
        }
        verifyNoInteractions(accounts, passwords);
    }

    @Test
    void neverPromotesAnExistingReader() {
        String email = "existing@fixture.invalid";
        env.setProperty("deadlock.bootstrap.admin.email", email);
        env.setProperty("deadlock.bootstrap.admin.password", "fixture-password");
        when(accounts.findById(email)).thenReturn(Optional.of(new WebAccount(email, "old", "USER")));
        assertThrows(IllegalStateException.class, () -> bootstrap.run(null));
        verify(accounts, never()).save(any());
    }
}
