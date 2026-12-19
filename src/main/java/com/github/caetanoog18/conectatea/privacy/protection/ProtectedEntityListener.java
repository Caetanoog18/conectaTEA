package com.github.caetanoog18.conectatea.privacy.protection;

import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;

import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ProtectedEntityListener {
    private final ObjectProvider<FieldProtectionService> protection;
    private final ObjectProvider<DataLookupService> lookup;
    private final boolean enabled;

    public ProtectedEntityListener(
            ObjectProvider<FieldProtectionService> protection,
            ObjectProvider<DataLookupService> lookup,
            @Value("${app.privacy.enabled:false}")
            boolean enabled
    ) {
        this.protection = protection;
        this.lookup = lookup;
        this.enabled = enabled;
    }

    @PrePersist
    @PreUpdate
    public void protect(Object entity) {

        if (!enabled) {
            return;
        }

        if (!(entity instanceof ProtectedEntity protectedEntity)) {
            throw new IllegalStateException("Unsupported protected entity");
        }

        protectedEntity.protectFields(
                protection.getObject(),
                lookup.getObject()
        );
    }
}