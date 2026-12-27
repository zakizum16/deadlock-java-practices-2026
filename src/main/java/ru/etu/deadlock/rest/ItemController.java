package ru.etu.deadlock.rest;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.etu.deadlock.domain.Item;
import ru.etu.deadlock.repository.ItemRepository;
import ru.etu.deadlock.rest.dto.ItemDto;
import ru.etu.deadlock.service.CrudService;

@RestController
@RequestMapping("/api/items")
public class ItemController extends CrudController<Item, Long, ItemDto> {
    public ItemController(ItemRepository repository, CrudService operations) {
        super(repository, operations, "itemId");
    }

    @Override
    protected Long parse(String value) { return Long.valueOf(value); }

    @Override
    protected Long dtoId(ItemDto d) { return d.itemId(); }

    @Override
    protected ItemDto dto(Item row) {
        return new ItemDto(
                row.getItemId(),
                row.getName(),
                row.getClassName(),
                row.getItemSlotType(),
                row.getItemTier(),
                row.getCost());
    }

    @Override
    protected Item newEntity(ItemDto d) {
        Item row = new Item();
        row.setItemId(d.itemId());
        updateFields(row, d);
        return row;
    }

    @Override
    protected void updateFields(Item row, ItemDto d) {
        row.setName(d.name());
        row.setClassName(d.className());
        row.setItemSlotType(d.itemSlotType());
        row.setItemTier(d.itemTier());
        row.setCost(d.cost());
    }
}
