package ru.etu.deadlock.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.etu.deadlock.domain.GameMatch;

public interface GameMatchRepository extends JpaRepository<GameMatch, Long> {
}
