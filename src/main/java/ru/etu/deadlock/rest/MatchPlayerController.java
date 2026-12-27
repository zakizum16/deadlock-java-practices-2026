package ru.etu.deadlock.rest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.etu.deadlock.domain.MatchPlayer;
import ru.etu.deadlock.repository.MatchPlayerRepository;
import ru.etu.deadlock.rest.dto.MatchPlayerDto;
import ru.etu.deadlock.service.CrudService;
import ru.etu.deadlock.service.StatisticsService;

@RestController
@RequestMapping("/api/match-players")
public class MatchPlayerController extends CrudController<MatchPlayer, Long, MatchPlayerDto> {
    private final StatisticsService stats;

    public MatchPlayerController(MatchPlayerRepository repository, CrudService operations, StatisticsService stats) {
        super(repository, operations, "participantId");
        this.stats = stats;
    }

    @GetMapping("/by-match/{matchId}")
    public PageResult<MatchPlayerDto> participants(@PathVariable Long matchId,
                                                   @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return PageResult.from(stats.roster(matchId, page, size), this::dto);
    }

    @Override
    protected Long parse(String value) { return Long.valueOf(value); }

    @Override
    protected Long dtoId(MatchPlayerDto d) { return d.participantId(); }

    @Override
    protected boolean generated() { return true; }

    @Override
    protected MatchPlayerDto dto(MatchPlayer row) {
        return new MatchPlayerDto(
                row.getParticipantId(),
                row.getMatchId(),
                row.getAccountId(),
                row.getHeroId(),
                row.getPlayerSlot(),
                row.getTeam(),
                row.getAssignedLane(),
                row.getKills(),
                row.getDeaths(),
                row.getAssists(),
                row.getNetWorth(),
                row.getLevel(),
                row.getLastHits(),
                row.getDenies());
    }

    @Override
    protected MatchPlayer newEntity(MatchPlayerDto d) {
        MatchPlayer row = new MatchPlayer();

        updateFields(row, d);
        return row;
    }

    @Override
    protected void updateFields(MatchPlayer row, MatchPlayerDto d) {
        row.setMatchId(d.matchId());
        row.setAccountId(d.accountId());
        row.setHeroId(d.heroId());
        row.setPlayerSlot(d.playerSlot());
        row.setTeam(d.team());
        row.setAssignedLane(d.assignedLane());
        row.setKills(d.kills());
        row.setDeaths(d.deaths());
        row.setAssists(d.assists());
        row.setNetWorth(d.netWorth());
        row.setLevel(d.level());
        row.setLastHits(d.lastHits());
        row.setDenies(d.denies());
    }
}
