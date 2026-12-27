package ru.etu.deadlock.rest;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.Objects;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.etu.deadlock.domain.PersistableRow;
import ru.etu.deadlock.service.CrudService;

/**
 * Resource-specific subclasses provide explicit DTO mappings and key parsing.
 */
public abstract class CrudController<E extends PersistableRow<I>, I, D> {
    private final JpaRepository<E, I> rows;
    private final CrudService operations;
    private final String[] sortKey;

    protected CrudController(JpaRepository<E, I> rows, CrudService operations, String... sortKey) {
        this.rows = rows;
        this.operations = operations;
        this.sortKey = sortKey.clone();
    }

    protected abstract I parse(String value);

    protected abstract I dtoId(D dto);

    protected abstract D dto(E entity);

    protected abstract E newEntity(D dto);

    protected abstract void updateFields(E entity, D dto);

    protected boolean generated() { return false; }

    protected String format(I id) { return id.toString(); }

    private I key(String raw) {
        try {
            return parse(raw);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid record identifier");
        }
    }

    @GetMapping
    public PageResult<D> list(@RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "20") int size) {
        return PageResult.from(operations.list(rows, page, size, sortKey), this::dto);
    }

    @GetMapping("/{id}")
    public D find(@PathVariable String id) {
        return dto(operations.get(rows, key(id)));
    }

    @PostMapping
    public ResponseEntity<D> create(@Valid @RequestBody D input) {
        if (generated() && dtoId(input) != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Database assigns this identifier");
        }
        E saved = operations.create(rows, newEntity(input));
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .pathSegment(format(saved.getId())).build().toUri();
        return ResponseEntity.created(location).body(dto(saved));
    }

    @PutMapping("/{id}")
    public D replace(@PathVariable String id, @Valid @RequestBody D input) {
        I value = key(id);
        if ((!generated() || dtoId(input) != null) && !Objects.equals(value, dtoId(input))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Path and body identifiers differ");
        }
        return dto(operations.update(rows, value, entity -> updateFields(entity, input)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        operations.delete(rows, key(id));
    }
}
