package ru.etu.deadlock.service;

import java.util.function.Consumer;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.etu.deadlock.domain.PersistableRow;

/**
 * Application service contract shared by all statistics resources.
 */
public interface CrudService {

    <E, I> Page<E> list(JpaRepository<E, I> rows, int page, int size, String... key);

    <E, I> E get(JpaRepository<E, I> rows, I id);

    <E extends PersistableRow<I>, I> E create(JpaRepository<E, I> rows, E row);

    <E, I> E update(JpaRepository<E, I> rows, I id, Consumer<E> replaceFields);

    <E, I> void delete(JpaRepository<E, I> rows, I id);
}
