package ru.etu.deadlock.security;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WebAccountRepository extends JpaRepository<WebAccount, String> {
    boolean existsByEmailAndSessionVersion(String email, UUID sessionVersion);
}
