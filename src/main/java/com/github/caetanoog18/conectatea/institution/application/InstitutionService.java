package com.github.caetanoog18.conectatea.institution.application;

import com.github.caetanoog18.conectatea.institution.api.dto.InstitutionRequest;
import com.github.caetanoog18.conectatea.institution.api.dto.InstitutionResponse;
import com.github.caetanoog18.conectatea.institution.application.exception.InstitutionAlreadyExistsException;
import com.github.caetanoog18.conectatea.institution.application.exception.InstitutionNotFoundException;
import com.github.caetanoog18.conectatea.institution.domain.Institution;
import com.github.caetanoog18.conectatea.institution.infrastructure.InstitutionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.identity.infrastructure.UserRepository;
import com.github.caetanoog18.conectatea.institution.infrastructure.InstitutionMembershipRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class InstitutionService {
    private final InstitutionRepository institutionRepository;
    private final InstitutionMembershipRepository memberships;
    private final CurrentInstitutionService current;
    private final UserRepository users;
    private final String platformEmail;

    public InstitutionService(
            InstitutionRepository institutionRepository,
            InstitutionMembershipRepository memberships,
            CurrentInstitutionService current,
            UserRepository users,
            @Value("${app.platform.admin-email:${app.bootstrap.admin.email:}}") String platformEmail
    ) {
        this.institutionRepository = institutionRepository;
        this.memberships = memberships;
        this.current = current;
        this.users = users;
        this.platformEmail = platformEmail.trim();
    }

    public record School(UUID id, String name, String city, String state) {
        static School from(Institution institution) {
            return new School(institution.getId(), institution.getName(), institution.getCity(), institution.getState());
        }
    }

    public record Directory(boolean platformAdmin, List<School> schools) {
    }

    public Directory directory() {
        User user = account();
        List<School> schools = memberships.findActiveByUserEmail(user.getEmail()).stream()
                .filter(link -> link.getRole() == user.getRole())
                .map(link -> School.from(link.getInstitution()))
                .sorted(Comparator.comparing(School::name).thenComparing(School::id))
                .toList();

        return new Directory(isPlatformAdmin(user), schools);
    }

    public void requireSelection(UUID id) {
        InstitutionContext context = current.requireAccess(id);
        User user = account();
        if (!context.userId().equals(user.getId()) || context.role() != user.getRole()) {
            throw denied();
        }
    }

    @Transactional
    public void addMember(UUID id, String email) {
        requirePlatformAdmin();
        requireSelection(id);
        User target = users.findByEmailIgnoreCase(email.trim())
                .filter(User::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active account not found"));

        memberships.registerAccount(id, target.getId());
        if (memberships.findActiveByUserEmailAndInstitutionId(target.getEmail(), id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Inactive membership");
        }
    }

    private User account() {
        if (!(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken auth)
                || !auth.isAuthenticated() || auth.getToken().getSubject() == null) {
            throw denied();
        }

        return users.findByEmailIgnoreCase(auth.getToken().getSubject())
                .filter(User::isActive)
                .orElseThrow(InstitutionService::denied);
    }

    private boolean isPlatformAdmin(User user) {
        return user.getRole() == UserRole.ADMINISTRATOR && platformEmail.equalsIgnoreCase(user.getEmail());
    }

    private User requirePlatformAdmin() {
        User user = account();
        if (!isPlatformAdmin(user)) {
            throw denied();
        }
        return user;
    }

    private static AccessDeniedException denied() {
        return new AccessDeniedException("Institution access denied");
    }

    @Transactional
    public InstitutionResponse create(InstitutionRequest request) {
        User owner = requirePlatformAdmin();
        Institution saved = save(createInstitution(request));
        memberships.registerAccount(saved.getId(), owner.getId());
        return InstitutionResponse.from(saved);
    }

    private Institution save(Institution institution) {
        try {
            return institutionRepository.saveAndFlush(institution);
        } catch (DataIntegrityViolationException exception) {
            throw new InstitutionAlreadyExistsException();
        }
    }

    public InstitutionResponse find() {
        if (institutionRepository.count() == 0) {
            throw new InstitutionNotFoundException();
        }

        return InstitutionResponse.from(findInstitution(current.getCurrent().institutionId()));
    }

    @Transactional
    public InstitutionResponse update(InstitutionRequest request) {
        Institution institution = findInstitution(current.requireAdministrator());
        institution.update(
                request.name(),
                request.taxId(),
                request.email(),
                request.phone(),
                request.street(),
                request.addressNumber(),
                request.complement(),
                request.district(),
                request.city(),
                request.state(),
                request.postalCode()
        );

        return InstitutionResponse.from(save(institution));
    }

    private Institution findInstitution(UUID id) {
        return institutionRepository.findById(id).orElseThrow(InstitutionNotFoundException::new);
    }

    private Institution createInstitution(InstitutionRequest request) {
        return new Institution(
                request.name(),
                request.taxId(),
                request.email(),
                request.phone(),
                request.street(),
                request.addressNumber(),
                request.complement(),
                request.district(),
                request.city(),
                request.state(),
                request.postalCode()
        );
    }
}