package com.github.caetanoog18.conectatea.institution.application;

import java.util.Optional;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.institution.domain.InstitutionMembership;
import com.github.caetanoog18.conectatea.institution.infrastructure.InstitutionMembershipRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class CurrentInstitutionService {
    private static final String INSTITUTION_CLAIM = "institution_id";

    private final InstitutionMembershipRepository membershipRepository;

    public CurrentInstitutionService(InstitutionMembershipRepository membershipRepository) {
        this.membershipRepository = membershipRepository;
    }

    public InstitutionContext getCurrent() {
        JwtAuthenticationToken authentication = getAuthentication();
        String email = getAuthenticatedEmail(authentication);

        Object institutionClaim = authentication.getToken().getClaims().get(INSTITUTION_CLAIM);

        if (institutionClaim == null) {
            return resolveSingleMembership(email);
        }

        UUID institutionId = parseInstitutionId(institutionClaim);

        return resolveMembership(email, institutionId);
    }

    public UUID requireAdministrator() {
        InstitutionContext context = getCurrent();

        if (context.role() != UserRole.ADMINISTRATOR) {
            throw accessDenied();
        }

        return context.institutionId();
    }

    public Optional<UUID> findAuditInstitution(UUID actorId) {
        if (actorId == null) {
            return Optional.empty();
        }

        try {
            InstitutionContext context = getCurrent();
            return Optional.of(context)
                    .filter(value -> actorId.equals(value.userId()))
                    .map(InstitutionContext::institutionId);
        } catch (AccessDeniedException exception) {
            return Optional.empty();
        }
    }

    public UUID requireMatchingAccount(User account) {
        InstitutionContext context = getCurrent();

        if (!context.userId().equals(account.getId()) || context.role() != account.getRole()) {
            throw accessDenied();
        }

        return context.institutionId();
    }

    public InstitutionContext requireAccess(UUID institutionId) {
        JwtAuthenticationToken authentication = getAuthentication();
        String email = getAuthenticatedEmail(authentication);

        if (institutionId == null) {
            throw accessDenied();
        }

        return resolveMembership(email, institutionId);
    }

    private JwtAuthenticationToken getAuthentication() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (!(authentication instanceof JwtAuthenticationToken jwt) || !jwt.isAuthenticated()) {
            throw accessDenied();
        }
        return jwt;
    }

    private String getAuthenticatedEmail(JwtAuthenticationToken authentication) {
        String email = authentication.getToken().getSubject();

        if (email == null || email.isBlank()) {
            throw accessDenied();
        }

        return email;
    }

    private InstitutionContext resolveSingleMembership(String email) {
        List<InstitutionMembership> memberships =
                membershipRepository.findActiveByUserEmail(email);

        if (memberships.size() != 1) {
            throw accessDenied();
        }

        return InstitutionContext.from(memberships.getFirst());
    }

    private InstitutionContext resolveMembership(String email, UUID institutionId) {
        return membershipRepository
                .findActiveByUserEmailAndInstitutionId(email, institutionId)
                .map(InstitutionContext::from)
                .orElseThrow(this::accessDenied);
    }

    private UUID parseInstitutionId(Object claim) {
        if (!(claim instanceof String value)) {
            throw accessDenied();
        }

        try {
            UUID institutionId = UUID.fromString(value);

            if (!institutionId.toString().equalsIgnoreCase(value)) {
                throw accessDenied();
            }

            return institutionId;
        } catch (IllegalArgumentException exception) {
            throw accessDenied();
        }
    }

    private AccessDeniedException accessDenied() {
        return new AccessDeniedException("Institution access denied");
    }
}