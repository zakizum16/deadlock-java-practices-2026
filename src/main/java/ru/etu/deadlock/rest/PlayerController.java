package ru.etu.deadlock.rest;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.etu.deadlock.domain.Player;
import ru.etu.deadlock.repository.PlayerRepository;
import ru.etu.deadlock.rest.dto.PlayerDto;
import ru.etu.deadlock.service.CrudService;

@RestController
@RequestMapping("/api/players")
public class PlayerController extends CrudController<Player, Long, PlayerDto> {
    public PlayerController(PlayerRepository repository, CrudService operations) {
        super(repository, operations, "accountId");
    }

    @Override
    protected Long parse(String value) { return Long.valueOf(value); }

    @Override
    protected Long dtoId(PlayerDto d) { return d.accountId(); }

    @Override
    protected PlayerDto dto(Player row) {
        return new PlayerDto(
                row.getAccountId(),
                row.getName());
    }

    @Override
    protected Player newEntity(PlayerDto d) {
        Player row = new Player();
        row.setAccountId(d.accountId());
        updateFields(row, d);
        return row;
    }

    @Override
    protected void updateFields(Player row, PlayerDto d) {
        row.setName(d.name());
    }
}
