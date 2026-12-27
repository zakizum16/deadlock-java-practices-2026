package ru.etu.deadlock.rest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.etu.deadlock.service.StatisticsService;

@RestController
@RequestMapping("/api/stats")
public class StatisticsController {
    private final StatisticsService stats;

    public StatisticsController(StatisticsService stats) { this.stats = stats; }

    @GetMapping("/overview")
    public StatisticsService.Overview overview() { return stats.overview(); }
}
