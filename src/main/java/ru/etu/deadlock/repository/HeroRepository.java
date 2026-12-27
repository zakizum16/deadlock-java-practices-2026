package ru.etu.deadlock.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.etu.deadlock.domain.Hero;

public interface HeroRepository extends JpaRepository<Hero, Integer> {
    Page<Hero> findByNameContainingIgnoreCase(String name, Pageable page);
}
