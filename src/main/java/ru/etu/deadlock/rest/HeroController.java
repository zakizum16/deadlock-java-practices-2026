package ru.etu.deadlock.rest;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.etu.deadlock.domain.Hero;
import ru.etu.deadlock.repository.HeroRepository;
import ru.etu.deadlock.rest.dto.HeroDto;
import ru.etu.deadlock.service.CrudService;
import ru.etu.deadlock.service.StatisticsService;

@RestController
@RequestMapping("/api/heroes")
public class HeroController extends CrudController<Hero, Integer, HeroDto> {
    private final StatisticsService stats;

    public HeroController(HeroRepository repository, CrudService operations, StatisticsService stats) {
        super(repository, operations, "heroId");
        this.stats = stats;
    }

    @GetMapping("/search")
    public PageResult<HeroDto> search(@RequestParam String name, @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "20") int size) {
        return PageResult.from(stats.searchHeroes(name, page, size), this::dto);
    }

    @Override
    protected Integer parse(String value) { return Integer.valueOf(value); }

    @Override
    protected Integer dtoId(HeroDto d) { return d.heroId(); }

    @Override
    protected HeroDto dto(Hero row) {
        return new HeroDto(
                row.getHeroId(),
                row.getName(),
                row.getClassName(),
                row.getHeroType(),
                row.getComplexity(),
                row.getLore(),
                row.getIsingame());
    }

    @Override
    protected Hero newEntity(HeroDto d) {
        Hero row = new Hero();
        row.setHeroId(d.heroId());
        updateFields(row, d);
        return row;
    }

    @Override
    protected void updateFields(Hero row, HeroDto d) {
        row.setName(d.name());
        row.setClassName(d.className());
        row.setHeroType(d.heroType());
        row.setComplexity(d.complexity());
        row.setLore(d.lore());
        row.setIsingame(d.isingame());
    }
}
