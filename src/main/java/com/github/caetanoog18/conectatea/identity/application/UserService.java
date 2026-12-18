package com.github.caetanoog18.conectatea.identity.application;

import com.github.caetanoog18.conectatea.institution.infrastructure.InstitutionMembershipRepository;
import com.github.caetanoog18.conectatea.institution.application.CurrentInstitutionService;
import com.github.caetanoog18.conectatea.institution.domain.InstitutionMembership;
import com.github.caetanoog18.conectatea.identity.api.dto.CreateUserRequest;
import com.github.caetanoog18.conectatea.shared.api.dto.PagedResponse;
import com.github.caetanoog18.conectatea.identity.api.dto.UpdateUserStatusRequest;
import com.github.caetanoog18.conectatea.identity.api.dto.UserResponse;
import com.github.caetanoog18.conectatea.identity.application.exception.EmailAlreadyInUseException;
import com.github.caetanoog18.conectatea.identity.application.exception.SelfDeactivationException;
import com.github.caetanoog18.conectatea.identity.application.exception.UserNotFoundException;
import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.identity.infrastructure.UserRepository;
import com.github.caetanoog18.conectatea.audit.application.AuditedOperation;
import com.github.caetanoog18.conectatea.audit.domain.AuditAction;
import com.github.caetanoog18.conectatea.shared.domain.Cpf;
import com.github.caetanoog18.conectatea.shared.domain.CpfAlreadyInUseException;
import com.github.caetanoog18.conectatea.shared.domain.RegistrationConflictException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class UserService {
    private final InstitutionMembershipRepository memberships;
    private final CurrentInstitutionService institutions;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditedOperation auditedOperation;

    private final String platformEmail;

    public UserService(
            @Value("${app.platform.admin-email:${app.bootstrap.admin.email:}}") String platformEmail,
            InstitutionMembershipRepository memberships,
            CurrentInstitutionService institutions,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditedOperation auditedOperation
    ) {
        this.platformEmail = platformEmail.trim();
        this.memberships = memberships;
        this.institutions = institutions;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditedOperation = auditedOperation;
    }

    @Transactional
    public UserResponse create(CreateUserRequest request, String authenticatedEmail) {
        return auditedOperation.execute(
                AuditAction.USER_CREATE,
                null,
                null,
                authenticatedEmail,
                () -> createUser(request),
                UserResponse::id
        );
    }

    private UserResponse createUser(CreateUserRequest request) {
        UUID institutionId = institutions.requireAdministrator();

        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new EmailAlreadyInUseException();
        }

        String cpf = Cpf.normalize(request.cpf());

        if (userRepository.existsByCpf(cpf)) {
            throw new CpfAlreadyInUseException();
        }

        User user = new User(
                request.fullName().trim(),
                request.email(),
                passwordEncoder.encode(request.password()),
                request.role(),
                cpf
        );

        try {
            User saved = userRepository.saveAndFlush(user);
            memberships.registerAccount(institutionId, saved.getId());
            return UserResponse.from(saved);
        } catch (DataIntegrityViolationException exception) {
            throw new RegistrationConflictException();
        }
    }

    public PagedResponse<UserResponse> findAll(int page, int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("user.fullName", "id.userId"));
        Page<UserResponse> users = memberships
                .findAllById_InstitutionId(institutions.requireAdministrator(), pageable)
                .map(UserResponse::fromMembership);

        return PagedResponse.from(users);
    }

    public UserResponse findById(UUID userId) {
        return UserResponse.fromMembership(findMembership(userId));
    }

    @Transactional
    public UserResponse updateStatus(UUID userId, UpdateUserStatusRequest request, String authenticatedEmail) {
        return auditedOperation.execute(
                AuditAction.USER_STATUS_UPDATE,
                null,
                userId,
                authenticatedEmail,
                () -> updateUserStatus(userId, request, authenticatedEmail), UserResponse::id);
    }

    private UserResponse updateUserStatus(UUID userId, UpdateUserStatusRequest request, String authenticatedEmail) {
        InstitutionMembership membership = findMembership(userId);
        User user = membership.getUser();

        if (!request.active() && user.getEmail().equalsIgnoreCase(authenticatedEmail)) {
            throw new SelfDeactivationException();
        }

        if (!request.active() && user.getEmail().equalsIgnoreCase(platformEmail)) {
            throw new RegistrationConflictException();
        }

        boolean singleMembership = memberships.countById_UserId(userId) == 1;
        if (request.active()) {
            if (!user.isActive() && !singleMembership) {
                throw new RegistrationConflictException();
            }
            membership.activate();
            if (singleMembership) {
                user.activate();
            }
        } else {
            membership.deactivate();
            if (singleMembership) {
                user.deactivate();
            }
        }

        memberships.flush();
        return UserResponse.fromMembership(membership);
    }

    private InstitutionMembership findMembership(UUID userId) {
        return memberships.findById_InstitutionIdAndId_UserId(institutions.requireAdministrator(), userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
    }
}