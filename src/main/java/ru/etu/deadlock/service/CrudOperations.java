package ru.etu.deadlock.service;

import java.util.function.Consumer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.etu.deadlock.domain.PersistableRow;

@Service
@Transactional(readOnly = true)
public class CrudOperations implements CrudService {
    @Override
    public <E, I> Page<E> list(JpaRepository<E, I> rows, int page, int size, String... key) {
        return rows.findAll(pageRequest(page, size, key));
    }

    public static PageRequest pageRequest(int page, int size, String... key) {
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid page, size or offset");
        }
        return PageRequest.of(page, size, Sort.by(key));
    }

    @Override
    public <E, I> E get(JpaRepository<E, I> rows, I id) {
        return rows.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Record not found"));
    }

    @Override
    @Transactional
    public <E extends PersistableRow<I>, I> E create(JpaRepository<E, I> rows, E row) {
        if (row.getId() != null && rows.existsById(row.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Identifier already exists");
        }
        return rows.saveAndFlush(row);
    }

    @Override
    @Transactional
    public <E, I> E update(JpaRepository<E, I> rows, I id, Consumer<E> replaceFields) {
        E existing = get(rows, id);
        replaceFields.accept(existing);
        return rows.saveAndFlush(existing);
    }

    @Override
    @Transactional
    public <E, I> void delete(JpaRepository<E, I> rows, I id) {
        rows.delete(get(rows, id));
        rows.flush();
    }
}
