package ru.etu.deadlock.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.etu.deadlock.domain.AbilityUpgrade;
import ru.etu.deadlock.domain.EventKey;

public interface AbilityUpgradeRepository extends JpaRepository<AbilityUpgrade, EventKey> {
}
