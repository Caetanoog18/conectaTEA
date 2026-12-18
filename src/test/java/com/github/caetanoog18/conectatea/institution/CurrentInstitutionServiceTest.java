package com.github.caetanoog18.conectatea.institution;

import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.institution.application.CurrentInstitutionService;
import com.github.caetanoog18.conectatea.institution.application.InstitutionContext;
import com.github.caetanoog18.conectatea.institution.domain.Institution;
import com.github.caetanoog18.conectatea.institution.domain.InstitutionMembership;
import com.github.caetanoog18.conectatea.institution.infrastructure.InstitutionMembershipRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CurrentInstitutionServiceTest {
    private static final String USER_EMAIL = "teacher@example.com";

    private final UUID institutionId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    private InstitutionMembershipRepository membershipRepository;
    private CurrentInstitutionService service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        membershipRepository = mock(InstitutionMembershipRepository.class);
        service = new CurrentInstitutionService(membershipRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldResolveSingleActiveMembership() {
        authenticate(null);

        InstitutionMembership membership = createMembership(institutionId);

        when(membershipRepository.findActiveByUserEmail(USER_EMAIL))
                .thenReturn(List.of(membership));

        InstitutionContext context = service.getCurrent();

        assertThat(context.institutionId()).isEqualTo(institutionId);
        assertThat(context.userId()).isEqualTo(userId);
        assertThat(context.role()).isEqualTo(UserRole.TEACHER);
    }

    @Test
    void shouldResolveInstitutionFromToken() {
        authenticate(institutionId.toString());

        InstitutionMembership membership = createMembership(institutionId);

        when(membershipRepository.findActiveByUserEmailAndInstitutionId(
                USER_EMAIL,
                institutionId
        )).thenReturn(Optional.of(membership));

        InstitutionContext context = service.getCurrent();

        assertThat(context.institutionId()).isEqualTo(institutionId);
        assertThat(context.userId()).isEqualTo(userId);
    }

    @Test
    void shouldDenyAccessWithoutAuthentication() {
        assertThatThrownBy(service::getCurrent)
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(membershipRepository);
    }

    @Test
    void shouldDenyAccessWithoutMembership() {
        authenticate(null);

        when(membershipRepository.findActiveByUserEmail(USER_EMAIL))
                .thenReturn(List.of());

        assertThatThrownBy(service::getCurrent)
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldRequireSelectionWhenMultipleMembershipsExist() {
        authenticate(null);

        InstitutionMembership firstMembership =
                createMembership(institutionId);

        InstitutionMembership secondMembership =
                createMembership(UUID.randomUUID());

        when(membershipRepository.findActiveByUserEmail(USER_EMAIL))
                .thenReturn(List.of(firstMembership, secondMembership));

        assertThatThrownBy(service::getCurrent)
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldRejectInvalidInstitutionClaim() {
        authenticate("invalid-institution");

        assertThatThrownBy(service::getCurrent)
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(membershipRepository);
    }

    @Test
    void shouldRejectUnauthorizedInstitution() {
        authenticate(institutionId.toString());

        when(membershipRepository.findActiveByUserEmailAndInstitutionId(
                USER_EMAIL,
                institutionId
        )).thenReturn(Optional.empty());

        assertThatThrownBy(service::getCurrent)
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldAllowExplicitAccessToAuthorizedInstitution() {
        authenticate(null);

        InstitutionMembership membership = createMembership(institutionId);

        when(membershipRepository.findActiveByUserEmailAndInstitutionId(
                USER_EMAIL,
                institutionId
        )).thenReturn(Optional.of(membership));

        InstitutionContext context = service.requireAccess(institutionId);

        assertThat(context.institutionId()).isEqualTo(institutionId);
        assertThat(context.role()).isEqualTo(UserRole.TEACHER);
    }

    @Test
    void shouldRejectExplicitAccessToUnauthorizedInstitution() {
        authenticate(null);

        when(membershipRepository.findActiveByUserEmailAndInstitutionId(
                USER_EMAIL,
                institutionId
        )).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.requireAccess(institutionId))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldRejectNullInstitutionId() {
        authenticate(null);

        assertThatThrownBy(() -> service.requireAccess(null))
                .isInstanceOf(AccessDeniedException.class);

        verifyNoInteractions(membershipRepository);
    }

    @Test
    void shouldUseMembershipRoleInsteadOfGlobalRole() {
        authenticate(institutionId.toString());

        InstitutionMembership membership = createMembership(institutionId);
        membership.changeRole(UserRole.PEDAGOGICAL_COORDINATOR);

        when(membershipRepository.findActiveByUserEmailAndInstitutionId(
                USER_EMAIL,
                institutionId
        )).thenReturn(Optional.of(membership));

        InstitutionContext context = service.getCurrent();

        assertThat(context.role())
                .isEqualTo(UserRole.PEDAGOGICAL_COORDINATOR);
    }

    private InstitutionMembership createMembership(UUID selectedInstitutionId) {
        Institution institution = mock(Institution.class);
        User user = mock(User.class);

        when(institution.getId()).thenReturn(selectedInstitutionId);
        when(user.getId()).thenReturn(userId);

        return new InstitutionMembership(
                institution,
                user,
                UserRole.TEACHER
        );
    }

    private void authenticate(String selectedInstitutionId) {
        Jwt.Builder builder = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject(USER_EMAIL)
                .claim("roles", List.of("TEACHER"));

        if (selectedInstitutionId != null) {
            builder.claim("institution_id", selectedInstitutionId);
        }

        JwtAuthenticationToken authentication =
                new JwtAuthenticationToken(builder.build(), List.of());

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);
    }
}