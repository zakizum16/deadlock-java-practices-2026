package ru.etu.deadlock.domain;

import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

/**
 * Assigned database keys must use INSERT on creation, never a silent upsert.
 */
@MappedSuperclass
public abstract class PersistableRow<I> implements Persistable<I> {
    @Transient
    private boolean newRow = true;

    @Override
    public boolean isNew() {
        return newRow;
    }

    @PostLoad
    @PostPersist
    protected void markPersisted() {
        newRow = false;
    }
}
