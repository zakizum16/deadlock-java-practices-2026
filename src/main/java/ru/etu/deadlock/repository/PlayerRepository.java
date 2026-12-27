package ru.etu.deadlock.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.etu.deadlock.domain.Player;

public interface PlayerRepository extends JpaRepository<Player, Long> {
}
