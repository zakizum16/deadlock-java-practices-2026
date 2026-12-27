package ru.etu.deadlock.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.etu.deadlock.domain.Item;

public interface ItemRepository extends JpaRepository<Item, Long> {
}
