package ru.etu.deadlock.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "items")
public class Item extends PersistableRow<Long> {
    @Id
    @Column(name = "item_id", nullable = false)
    private Long itemId;

    @Column(name = "name", nullable = false, columnDefinition = "text")
    private String name;

    @Column(name = "class_name", nullable = false, columnDefinition = "text")
    private String className;

    @Column(name = "item_slot_type", columnDefinition = "text")
    private String itemSlotType;

    @Column(name = "item_tier")
    private Short itemTier;

    @Column(name = "cost")
    private Integer cost;

    @Override
    public Long getId() { return itemId; }

    public Long getItemId() { return itemId; }

    public void setItemId(Long value) { itemId = value; }

    public String getName() { return name; }

    public void setName(String value) { name = value; }

    public String getClassName() { return className; }

    public void setClassName(String value) { className = value; }

    public String getItemSlotType() { return itemSlotType; }

    public void setItemSlotType(String value) { itemSlotType = value; }

    public Short getItemTier() { return itemTier; }

    public void setItemTier(Short value) { itemTier = value; }

    public Integer getCost() { return cost; }

    public void setCost(Integer value) { cost = value; }
}
