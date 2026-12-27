package ru.etu.deadlock.rest;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.etu.deadlock.domain.GameMatch;
import ru.etu.deadlock.repository.GameMatchRepository;
import ru.etu.deadlock.rest.dto.GameMatchDto;
import ru.etu.deadlock.service.CrudService;

@RestController
@RequestMapping("/api/matches")
public class GameMatchController extends CrudController<GameMatch, Long, GameMatchDto> {
    public GameMatchController(GameMatchRepository repository, CrudService operations) {
        super(repository, operations, "matchId");
    }

    @Override
    protected Long parse(String value) { return Long.valueOf(value); }

    @Override
    protected Long dtoId(GameMatchDto d) { return d.matchId(); }

    @Override
    protected GameMatchDto dto(GameMatch row) {
        return new GameMatchDto(
                row.getMatchId(),
                row.getStartedAt(),
                row.getDurationS(),
                row.getWinningTeam(),
                row.getGameMode(),
                row.getMatchMode(),
                row.getGameModeVersion(),
                row.getAverageBadgeTeam0(),
                row.getAverageBadgeTeam1());
    }

    @Override
    protected GameMatch newEntity(GameMatchDto d) {
        GameMatch row = new GameMatch();
        row.setMatchId(d.matchId());
        updateFields(row, d);
        return row;
    }

    @Override
    protected void updateFields(GameMatch row, GameMatchDto d) {
        row.setStartedAt(d.startedAt());
        row.setDurationS(d.durationS());
        row.setWinningTeam(d.winningTeam());
        row.setGameMode(d.gameMode());
        row.setMatchMode(d.matchMode());
        row.setGameModeVersion(d.gameModeVersion());
        row.setAverageBadgeTeam0(d.averageBadgeTeam0());
        row.setAverageBadgeTeam1(d.averageBadgeTeam1());
    }
}
