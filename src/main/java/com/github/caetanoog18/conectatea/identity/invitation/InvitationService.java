package com.github.caetanoog18.conectatea.identity.invitation;

import com.github.caetanoog18.conectatea.audit.domain.AuditAction;
import com.github.caetanoog18.conectatea.audit.domain.AuditEvent;
import com.github.caetanoog18.conectatea.audit.domain.AuditOutcome;
import com.github.caetanoog18.conectatea.audit.infrastructure.AuditEventRepository;
import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.identity.infrastructure.UserRepository;
import com.github.caetanoog18.conectatea.institution.application.CurrentInstitutionService;
import com.github.caetanoog18.conectatea.institution.infrastructure.InstitutionMembershipRepository;
import com.github.caetanoog18.conectatea.messaging.InvitationOutbox;
import com.github.caetanoog18.conectatea.shared.domain.Cpf;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class InvitationService {
    private final InvitationRepository invitations;
    private final InvitationTokenService tokens;
    private final InvitationMailService mail;
    private final CurrentInstitutionService institutions;
    private final InstitutionMembershipRepository memberships;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuditEventRepository audit;
    private final Clock clock;
    private final Duration validity;
    private final ObjectProvider<InvitationOutbox> outbox;
    private final boolean messagingEnabled;

    public InvitationService(
            InvitationRepository invitations,
            InvitationTokenService tokens,
            InvitationMailService mail,
            CurrentInstitutionService institutions,
            InstitutionMembershipRepository memberships,
            UserRepository users,
            PasswordEncoder passwordEncoder,
            AuditEventRepository audit,
            Clock clock,
            @Value("${app.invitation.validity:PT24H}") Duration validity,
            ObjectProvider<InvitationOutbox> outbox,
            @Value("${app.messaging.enabled:false}") boolean messagingEnabled
    ) {
        if (validity.isNegative() || validity.isZero()) {
            throw new IllegalArgumentException("Invitation validity must be positive");
        }

        this.invitations = invitations;
        this.tokens = tokens;
        this.mail = mail;
        this.institutions = institutions;
        this.memberships = memberships;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
        this.clock = clock;
        this.validity = validity;
        this.outbox = outbox;
        this.messagingEnabled = messagingEnabled;
    }

    @Transactional
    public void send(SendInvitationRequest request) {
        UUID institutionId = institutions.requireAdministrator();
        UUID administratorId = institutions.getCurrent().userId();

        String email = request.email().strip().toLowerCase(Locale.ROOT);

        if (users.existsByEmailIgnoreCase(email)) {
            throw registrationConflict();
        }

        Instant now = clock.instant();
        String token = tokens.generate();

        Invitation invitation = new Invitation(
                UUID.randomUUID(),
                institutionId,
                administratorId,
                email,
                request.role(),
                now.plus(validity),
                null,
                null
        );

        invitations.revokePending(institutionId, email, now);

        try {
            invitations.save(invitation, tokens.hash(token), now);
        } catch (DataIntegrityViolationException exception) {
            throw registrationConflict();
        }

        if (messagingEnabled) {
            outbox.getObject().enqueue(invitation, token);
            return;
        }

        mail.send(invitation, token);
    }

    @Transactional
    public UUID accept(AcceptInvitationRequest request) {
        Invitation invitation = findAvailableInvitation(request.token());

        validateAdministrator(invitation);

        String cpf = Cpf.normalize(request.cpf());

        validateRegistration(invitation.email(), cpf);
        validatePassword(request.password());

        User user = new User(
                request.fullName().strip(),
                invitation.email(),
                passwordEncoder.encode(request.password()),
                invitation.role(),
                cpf
        );

        try {
            User saved = users.saveAndFlush(user);

            memberships.registerAccount(
                    invitation.institutionId(),
                    saved.getId()
            );

            if (!invitations.markAccepted(invitation.id(), clock.instant())) {
                throw invalidInvitation();
            }

            UUID requestId = UUID.randomUUID();

            audit.save(new AuditEvent(
                    invitation.invitedBy(),
                    AuditAction.USER_CREATE,
                    AuditOutcome.SUCCESS,
                    null,
                    saved.getId(),
                    requestId,
                    invitation.institutionId()
            ));

            return requestId;
        } catch (DataIntegrityViolationException exception) {
            throw registrationConflict();
        }
    }

    private Invitation findAvailableInvitation(String token) {
        String hash = tokens.hash(token);

        return invitations.findByTokenHashForUpdate(hash)
                .filter(invitation -> invitation.isAvailableAt(clock.instant()))
                .orElseThrow(this::invalidInvitation);
    }

    private void validateAdministrator(Invitation invitation) {
        if (!invitations.hasActiveAdministrator(invitation.institutionId(), invitation.invitedBy())) {
            throw invalidInvitation();
        }
    }

    private void validateRegistration(String email, String cpf) {
        if (users.existsByEmailIgnoreCase(email) || users.existsByCpf(cpf)) {
            throw registrationConflict();
        }
    }

    private void validatePassword(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password exceeds the supported byte length"
            );
        }
    }

    private ResponseStatusException invalidInvitation() {
        return new ResponseStatusException(HttpStatus.GONE, "Invitation is invalid or expired");
    }

    private ResponseStatusException registrationConflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "Registration conflict");
    }
}