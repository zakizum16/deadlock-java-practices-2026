package ru.etu.deadlock.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.etu.deadlock.domain.MatchPlayer;

public interface MatchPlayerRepository extends JpaRepository<MatchPlayer, Long> {
    Page<MatchPlayer> findByMatchId(Long matchId, Pageable page);
}
