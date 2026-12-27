package ru.etu.deadlock.service;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.etu.deadlock.domain.Hero;
import ru.etu.deadlock.domain.MatchPlayer;
import ru.etu.deadlock.repository.HeroRepository;
import ru.etu.deadlock.repository.MatchPlayerRepository;

@Service
@Transactional(readOnly = true)
public class StatisticsService {
    public record HeroStats(int heroId, String name, long played, long victories) {
    }

    public record Overview(long matches, long players, long participants, List<HeroStats> mostPlayedHeroes) {
    }

    private final JdbcTemplate db;
    private final HeroRepository heroes;
    private final MatchPlayerRepository participants;

    public StatisticsService(JdbcTemplate db, HeroRepository heroes, MatchPlayerRepository participants) {
        this.db = db;
        this.heroes = heroes;
        this.participants = participants;
    }

    public Page<Hero> searchHeroes(String name, int page, int size) {
        String term = name.strip();
        if (term.isEmpty() || term.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "name must contain 1..100 characters");
        }
        return heroes.findByNameContainingIgnoreCase(term, CrudOperations.pageRequest(page, size, "heroId"));
    }

    public Page<MatchPlayer> roster(long matchId, int page, int size) {
        return participants.findByMatchId(matchId,
                CrudOperations.pageRequest(page, size, "playerSlot", "participantId"));
    }

    public Overview overview() {
        long[] totals = db.queryForObject("""
                select (select count(*) from matches), (select count(*) from players),
                       (select count(*) from match_players)
                """, (rs, i) -> new long[]{rs.getLong(1), rs.getLong(2), rs.getLong(3)});
        List<HeroStats> top = db.query("""
                select h.hero_id, h.name, count(*) as played,
                       sum(case when mp.team=m.winning_team then 1 else 0 end) as victories
                from match_players mp join heroes h on h.hero_id=mp.hero_id
                join matches m on m.match_id=mp.match_id
                group by h.hero_id,h.name order by played desc,h.hero_id limit 10
                """, (rs, i) -> new HeroStats(rs.getInt(1), rs.getString(2), rs.getLong(3), rs.getLong(4)));
        return new Overview(totals[0], totals[1], totals[2], List.copyOf(top));
    }
}
