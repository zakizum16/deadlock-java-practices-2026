package ru.etu.deadlock.rest;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.etu.deadlock.domain.EventKey;
import ru.etu.deadlock.domain.ItemPurchase;
import ru.etu.deadlock.repository.ItemPurchaseRepository;
import ru.etu.deadlock.rest.dto.ItemPurchaseDto;
import ru.etu.deadlock.service.CrudService;

@RestController
@RequestMapping("/api/item-purchases")
public class ItemPurchaseController extends CrudController<ItemPurchase, EventKey, ItemPurchaseDto> {
    public ItemPurchaseController(ItemPurchaseRepository repository, CrudService operations) {
        super(repository, operations, "participantId", "eventNo");
    }

    @Override
    protected EventKey parse(String value) { return EventKey.parse(value); }

    @Override
    protected EventKey dtoId(ItemPurchaseDto d) { return new EventKey(d.participantId(), d.eventNo()); }

    @Override
    protected ItemPurchaseDto dto(ItemPurchase row) {
        return new ItemPurchaseDto(
                row.getParticipantId(),
                row.getEventNo(),
                row.getItemId(),
                row.getGameTimeS(),
                row.getSoldTimeS(),
                row.getFlags(),
                row.getUpgradeId());
    }

    @Override
    protected ItemPurchase newEntity(ItemPurchaseDto d) {
        ItemPurchase row = new ItemPurchase();
        row.setParticipantId(d.participantId());
        row.setEventNo(d.eventNo());
        updateFields(row, d);
        return row;
    }

    @Override
    protected void updateFields(ItemPurchase row, ItemPurchaseDto d) {
        row.setItemId(d.itemId());
        row.setGameTimeS(d.gameTimeS());
        row.setSoldTimeS(d.soldTimeS());
        row.setFlags(d.flags());
        row.setUpgradeId(d.upgradeId());
    }
}
