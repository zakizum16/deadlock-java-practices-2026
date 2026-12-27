package ru.etu.deadlock.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.etu.deadlock.domain.Ability;

public interface AbilityRepository extends JpaRepository<Ability, Long> {
}
