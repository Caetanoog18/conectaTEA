package com.github.caetanoog18.conectatea.institution.application;

import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

import java.util.UUID;

@Component
@RequestScope
public class RegistrationAccess {
    private final CurrentInstitutionService institutions;
    private UUID institutionId;

    public RegistrationAccess(CurrentInstitutionService institutions) {
        this.institutions = institutions;
    }

    public UUID institutionId() {
        if (institutionId == null) {
            institutionId = resolveInstitution();
        }

        return institutionId;
    }

    private UUID resolveInstitution() {
        InstitutionContext context = institutions.getCurrent();

        if (context.role() != UserRole.ADMINISTRATOR && context.role() != UserRole.PEDAGOGICAL_COORDINATOR) {
            throw new AccessDeniedException("Registration access denied");
        }

        return context.institutionId();
    }
}