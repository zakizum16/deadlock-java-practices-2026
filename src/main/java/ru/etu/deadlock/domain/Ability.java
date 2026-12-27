package ru.etu.deadlock.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "abilities")
public class Ability extends PersistableRow<Long> {
    @Id
    @Column(name = "ability_id", nullable = false)
    private Long abilityId;

    @Column(name = "hero_id", nullable = false)
    private Integer heroId;

    @Column(name = "name", nullable = false, columnDefinition = "text")
    private String name;

    @Column(name = "class_name", nullable = false, columnDefinition = "text")
    private String className;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hero_id", insertable = false, updatable = false)
    private Hero hero;

    @Override
    public Long getId() { return abilityId; }

    public Long getAbilityId() { return abilityId; }

    public void setAbilityId(Long value) { abilityId = value; }

    public Integer getHeroId() { return heroId; }

    public void setHeroId(Integer value) { heroId = value; }

    public String getName() { return name; }

    public void setName(String value) { name = value; }

    public String getClassName() { return className; }

    public void setClassName(String value) { className = value; }
}
