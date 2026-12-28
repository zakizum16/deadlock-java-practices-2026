package ru.etu.deadlock.rest;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.etu.deadlock.service.StatisticsService;

@RestController
@RequestMapping("/api/stats")
public class StatisticsController {
    private final StatisticsService stats;

    public StatisticsController(StatisticsService stats) { this.stats = stats; }

    @GetMapping("/matches/{matchId}")
    public List<StatisticsService.Score> scoreboard(@PathVariable long matchId) {
        return stats.scoreboard(matchId);
    }

    @GetMapping("/participants/{participantId}/events")
    public List<StatisticsService.Event> events(@PathVariable long participantId) {
        return stats.events(participantId);
    }

    @GetMapping("/overview")
    public StatisticsService.Overview overview() { return stats.overview(); }
}
