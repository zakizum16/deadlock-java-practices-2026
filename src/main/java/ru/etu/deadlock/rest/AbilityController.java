package ru.etu.deadlock.rest;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.etu.deadlock.domain.Ability;
import ru.etu.deadlock.repository.AbilityRepository;
import ru.etu.deadlock.rest.dto.AbilityDto;
import ru.etu.deadlock.service.CrudService;

@RestController
@RequestMapping("/api/abilities")
public class AbilityController extends CrudController<Ability, Long, AbilityDto> {
    public AbilityController(AbilityRepository repository, CrudService operations) {
        super(repository, operations, "abilityId");
    }

    @Override
    protected Long parse(String value) { return Long.valueOf(value); }

    @Override
    protected Long dtoId(AbilityDto d) { return d.abilityId(); }

    @Override
    protected AbilityDto dto(Ability row) {
        return new AbilityDto(
                row.getAbilityId(),
                row.getHeroId(),
                row.getName(),
                row.getClassName());
    }

    @Override
    protected Ability newEntity(AbilityDto d) {
        Ability row = new Ability();
        row.setAbilityId(d.abilityId());
        updateFields(row, d);
        return row;
    }

    @Override
    protected void updateFields(Ability row, AbilityDto d) {
        row.setHeroId(d.heroId());
        row.setName(d.name());
        row.setClassName(d.className());
    }
}
