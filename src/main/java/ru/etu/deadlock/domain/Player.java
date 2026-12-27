package ru.etu.deadlock.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "players")
public class Player extends PersistableRow<Long> {
    @Id
    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(name = "name", columnDefinition = "text")
    private String name;

    @Override
    public Long getId() { return accountId; }

    public Long getAccountId() { return accountId; }

    public void setAccountId(Long value) { accountId = value; }

    public String getName() { return name; }

    public void setName(String value) { name = value; }
}
