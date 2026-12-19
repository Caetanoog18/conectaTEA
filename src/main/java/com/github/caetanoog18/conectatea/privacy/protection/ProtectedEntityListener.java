package com.github.caetanoog18.conectatea.privacy.protection;

import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;

import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

import org.springframework.stereotype.Component;

@Component
public class ProtectedEntityListener {
    private final FieldProtectionService protection;
    private final DataLookupService lookup;

    public ProtectedEntityListener(
            FieldProtectionService protection,
            DataLookupService lookup
    ) {
        this.protection = protection;
        this.lookup = lookup;
    }

    @PrePersist
    @PreUpdate
    public void protect(Object entity) {
        if (!(entity instanceof ProtectedEntity protectedEntity)) {
            throw new IllegalStateException("Unsupported protected entity");
        }

        protectedEntity.protectFields(
                protection,
                lookup
        );
    }

    @PostLoad
    public void recover(Object entity) {
        if (!(entity instanceof ProtectedEntity protectedEntity)) {
            throw new IllegalStateException("Unsupported protected entity");
        }

        protectedEntity.recoverFields(protection, lookup);
    }
}