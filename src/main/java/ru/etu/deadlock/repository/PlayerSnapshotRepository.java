package ru.etu.deadlock.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.etu.deadlock.domain.PlayerSnapshot;
import ru.etu.deadlock.domain.SnapshotKey;

public interface PlayerSnapshotRepository extends JpaRepository<PlayerSnapshot, SnapshotKey> {
}
