package ru.etu.deadlock.rest;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.etu.deadlock.domain.PlayerSnapshot;
import ru.etu.deadlock.domain.SnapshotKey;
import ru.etu.deadlock.repository.PlayerSnapshotRepository;
import ru.etu.deadlock.rest.dto.PlayerSnapshotDto;
import ru.etu.deadlock.service.CrudService;

@RestController
@RequestMapping("/api/player-snapshots")
public class PlayerSnapshotController extends CrudController<PlayerSnapshot, SnapshotKey, PlayerSnapshotDto> {
    public PlayerSnapshotController(PlayerSnapshotRepository repository, CrudService operations) {
        super(repository, operations, "participantId", "timeStampS");
    }

    @Override
    protected SnapshotKey parse(String value) { return SnapshotKey.parse(value); }

    @Override
    protected SnapshotKey dtoId(PlayerSnapshotDto d) { return new SnapshotKey(d.participantId(), d.timeStampS()); }

    @Override
    protected PlayerSnapshotDto dto(PlayerSnapshot row) {
        return new PlayerSnapshotDto(
                row.getParticipantId(),
                row.getTimeStampS(),
                row.getNetWorth(),
                row.getKills(),
                row.getDeaths(),
                row.getAssists(),
                row.getPlayerDamage(),
                row.getPlayerDamageTaken(),
                row.getPlayerHealing(),
                row.getLevel());
    }

    @Override
    protected PlayerSnapshot newEntity(PlayerSnapshotDto d) {
        PlayerSnapshot row = new PlayerSnapshot();
        row.setParticipantId(d.participantId());
        row.setTimeStampS(d.timeStampS());
        updateFields(row, d);
        return row;
    }

    @Override
    protected void updateFields(PlayerSnapshot row, PlayerSnapshotDto d) {
        row.setNetWorth(d.netWorth());
        row.setKills(d.kills());
        row.setDeaths(d.deaths());
        row.setAssists(d.assists());
        row.setPlayerDamage(d.playerDamage());
        row.setPlayerDamageTaken(d.playerDamageTaken());
        row.setPlayerHealing(d.playerHealing());
        row.setLevel(d.level());
    }
}
