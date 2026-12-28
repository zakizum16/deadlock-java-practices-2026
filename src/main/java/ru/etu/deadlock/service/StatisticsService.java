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

    public record Score(long participantId, int team, String player, String hero, int kills,
                        int deaths, int assists, int netWorth) { }

    public List<Score> scoreboard(long matchId) {
        return db.query("""
                select mp.participant_id, mp.team, p.name, h.name, mp.kills, mp.deaths, mp.assists, mp.net_worth
                from match_players mp join heroes h on h.hero_id = mp.hero_id
                join players p on p.account_id = mp.account_id
                where mp.match_id = ? order by mp.player_slot
                """, (rs, i) -> new Score(rs.getLong(1), rs.getInt(2), rs.getString(3), rs.getString(4),
                        rs.getInt(5), rs.getInt(6), rs.getInt(7), rs.getInt(8)), matchId);
    }

    public record Event(int seconds, String type, String name) { }

    public List<Event> events(long participantId) {
        return db.query("""
                select p.game_time_s, 'purchase', i.name, p.event_no
                from item_purchases p join items i on i.item_id = p.item_id where p.participant_id = ?
                union all
                select u.game_time_s, 'upgrade', a.name, u.event_no
                from ability_upgrades u join abilities a on a.ability_id = u.ability_id where u.participant_id = ?
                order by 1, 4, 2
                """, (rs, i) -> new Event(rs.getInt(1), rs.getString(2), rs.getString(3)),
                participantId, participantId);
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
