package ru.etu.deadlock.rest;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.etu.deadlock.domain.AbilityUpgrade;
import ru.etu.deadlock.domain.EventKey;
import ru.etu.deadlock.repository.AbilityUpgradeRepository;
import ru.etu.deadlock.rest.dto.AbilityUpgradeDto;
import ru.etu.deadlock.service.CrudService;

@RestController
@RequestMapping("/api/ability-upgrades")
public class AbilityUpgradeController extends CrudController<AbilityUpgrade, EventKey, AbilityUpgradeDto> {
    public AbilityUpgradeController(AbilityUpgradeRepository repository, CrudService operations) {
        super(repository, operations, "participantId", "eventNo");
    }

    @Override
    protected EventKey parse(String value) { return EventKey.parse(value); }

    @Override
    protected EventKey dtoId(AbilityUpgradeDto d) { return new EventKey(d.participantId(), d.eventNo()); }

    @Override
    protected AbilityUpgradeDto dto(AbilityUpgrade row) {
        return new AbilityUpgradeDto(
                row.getParticipantId(),
                row.getEventNo(),
                row.getAbilityId(),
                row.getGameTimeS(),
                row.getUpgradeInfo());
    }

    @Override
    protected AbilityUpgrade newEntity(AbilityUpgradeDto d) {
        AbilityUpgrade row = new AbilityUpgrade();
        row.setParticipantId(d.participantId());
        row.setEventNo(d.eventNo());
        updateFields(row, d);
        return row;
    }

    @Override
    protected void updateFields(AbilityUpgrade row, AbilityUpgradeDto d) {
        row.setAbilityId(d.abilityId());
        row.setGameTimeS(d.gameTimeS());
        row.setUpgradeInfo(d.upgradeInfo());
    }
}
