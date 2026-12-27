package ru.etu.deadlock.service;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import ru.etu.deadlock.domain.Player;
import ru.etu.deadlock.repository.PlayerRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CrudOperationsTest {
    @Mock
    PlayerRepository rows;
    CrudOperations service;

    @BeforeEach
    void setUp() {service = new CrudOperations();}

    @Test
    void refusesDuplicateBeforeChangingExistingData() {
        Player player = new Player();
        player.setAccountId(101L);
        when(rows.existsById(101L)).thenReturn(true);
        var ex = assertThrows(ResponseStatusException.class, () -> service.create(rows, player));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(rows, never()).saveAndFlush(any());
    }

    @Test
    void invalidPageIsRejectedBeforeQuery() {
        assertThrows(ResponseStatusException.class, () -> service.list(rows, -1, 10, "accountId"));
        assertThrows(ResponseStatusException.class, () -> service.list(rows, 0, 0, "accountId"));
        assertThrows(ResponseStatusException.class, () -> service.list(rows, 0, 101, "accountId"));
        verifyNoInteractions(rows);
    }

    @Test
    void pageUsesStableKeyOrder() {
        var request = PageRequest.of(1, 10, Sort.by("accountId"));
        when(rows.findAll(request)).thenReturn(Page.empty(request));
        assertEquals(1, service.list(rows, 1, 10, "accountId").getNumber());
        verify(rows).findAll(request);
    }

    @Test
    void absentResourceIsNotCreatedByPut() {
        when(rows.findById(5L)).thenReturn(Optional.empty());
        var ex = assertThrows(ResponseStatusException.class, () -> service.update(rows, 5L, p -> p.setName("A")));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(rows, never()).saveAndFlush(any());
    }
}
