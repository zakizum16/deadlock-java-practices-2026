package ru.etu.deadlock.repository;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import ru.etu.deadlock.domain.*;
import ru.etu.deadlock.service.StatisticsService;
import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {"spring.jpa.hibernate.ddl-auto=create-drop", "spring.sql.init.mode=never",
        "spring.flyway.enabled=false"})
@ActiveProfiles("test")
@Import(StatisticsService.class)
class RepositoryMappingTest {
    @Autowired
    TestEntityManager em;
    @Autowired
    HeroRepository heroes;
    @Autowired
    PlayerRepository players;
    @Autowired
    GameMatchRepository matches;
    @Autowired
    MatchPlayerRepository participants;
    @Autowired
    PlayerSnapshotRepository snapshots;
    @Autowired
    StatisticsService statistics;

    @Test
    void loadsCompositeKeyAndCountsRealRelationships() {
        Hero hero = new Hero();
        hero.setHeroId(901);
        hero.setName("Fixture Hero");
        hero.setClassName("fixture_hero");
        heroes.saveAndFlush(hero);
        Player player = new Player();
        player.setAccountId(902L);
        players.saveAndFlush(player);
        GameMatch match = new GameMatch();
        match.setMatchId(903L);
        match.setStartedAt(OffsetDateTime.parse("2026-01-01T10:00:00Z"));
        match.setDurationS(600);
        match.setWinningTeam((short) 1);
        match.setGameMode(1);
        match.setMatchMode(1);
        matches.saveAndFlush(match);
        MatchPlayer part = new MatchPlayer();
        part.setMatchId(903L);
        part.setAccountId(902L);
        part.setHeroId(901);
        part.setPlayerSlot((short) 0);
        part.setTeam((short) 1);
        part.setLevel((short) 1);
        part.setKills(3);
        part.setDeaths(2);
        part.setAssists(5);
        part.setNetWorth(600);
        participants.saveAndFlush(part);
        PlayerSnapshot snap = new PlayerSnapshot();
        snap.setParticipantId(part.getParticipantId());
        snap.setTimeStampS(30);
        snap.setKills(1);
        snap.setDeaths(0);
        snap.setAssists(1);
        snap.setNetWorth(200);
        snapshots.saveAndFlush(snap);
        em.clear();
        assertThat(snapshots.findById(new SnapshotKey(part.getParticipantId(), 30))).isPresent()
                .get().extracting(PlayerSnapshot::getNetWorth).isEqualTo(200);
        assertThat(snapshots.findById(new SnapshotKey(part.getParticipantId(), 31))).isEmpty();
        var summary = statistics.overview();
        assertThat(summary.participants()).isEqualTo(1);
        assertThat(summary.mostPlayedHeroes()).containsExactly(
                new StatisticsService.HeroStats(901, "Fixture Hero", 1, 1));
    }
}
