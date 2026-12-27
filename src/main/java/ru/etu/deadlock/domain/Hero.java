package ru.etu.deadlock.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "heroes")
public class Hero extends PersistableRow<Integer> {
    @Id
    @Column(name = "hero_id", nullable = false)
    private Integer heroId;

    @Column(name = "name", nullable = false, columnDefinition = "text")
    private String name;

    @Column(name = "class_name", nullable = false, columnDefinition = "text")
    private String className;

    @Column(name = "hero_type", columnDefinition = "text")
    private String heroType;

    @Column(name = "complexity")
    private Short complexity;

    @Column(name = "lore", columnDefinition = "text")
    private String lore;

    @Column(name = "isingame")
    private Boolean isingame;

    @Override
    public Integer getId() { return heroId; }

    public Integer getHeroId() { return heroId; }

    public void setHeroId(Integer value) { heroId = value; }

    public String getName() { return name; }

    public void setName(String value) { name = value; }

    public String getClassName() { return className; }

    public void setClassName(String value) { className = value; }

    public String getHeroType() { return heroType; }

    public void setHeroType(String value) { heroType = value; }

    public Short getComplexity() { return complexity; }

    public void setComplexity(Short value) { complexity = value; }

    public String getLore() { return lore; }

    public void setLore(String value) { lore = value; }

    public Boolean getIsingame() { return isingame; }

    public void setIsingame(Boolean value) { isingame = value; }
}
