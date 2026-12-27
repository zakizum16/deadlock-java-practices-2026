package ru.etu.deadlock.rest;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

public record PageResult<D>(List<D> content, int page, int size, long totalElements, int totalPages) {
    public static <E, D> PageResult<D> from(Page<E> results, Function<E, D> mapper) {
        return new PageResult<>(results.getContent().stream().map(mapper).toList(),
                results.getNumber(), results.getSize(), results.getTotalElements(), results.getTotalPages());
    }
}
