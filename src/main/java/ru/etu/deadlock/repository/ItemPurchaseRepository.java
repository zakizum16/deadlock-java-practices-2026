package ru.etu.deadlock.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.etu.deadlock.domain.EventKey;
import ru.etu.deadlock.domain.ItemPurchase;

public interface ItemPurchaseRepository extends JpaRepository<ItemPurchase, EventKey> {
}
