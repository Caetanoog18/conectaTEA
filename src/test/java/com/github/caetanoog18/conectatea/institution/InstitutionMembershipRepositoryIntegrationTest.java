package com.github.caetanoog18.conectatea.institution;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.identity.infrastructure.UserRepository;
import com.github.caetanoog18.conectatea.institution.domain.Institution;
import com.github.caetanoog18.conectatea.institution.domain.InstitutionMembership;
import com.github.caetanoog18.conectatea.institution.domain.InstitutionMembershipId;
import com.github.caetanoog18.conectatea.institution.infrastructure.InstitutionMembershipRepository;
import com.github.caetanoog18.conectatea.institution.infrastructure.InstitutionRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf="
})
@Transactional
class InstitutionMembershipRepositoryIntegrationTest {
    private static final String USER_EMAIL = "membership@example.com";

    @Autowired
    private InstitutionMembershipRepository membershipRepository;

    @Autowired
    private InstitutionRepository institutionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private EntityManager entityManager;

    private Institution institution;
    private User user;

    @BeforeEach
    void setUp() {
        institution = institutionRepository.saveAndFlush(
                new Institution(
                        "Test School",
                        null,
                        "school@example.com",
                        null,
                        null,
                        null,
                        null,
                        null,
                        "Blumenau",
                        "SC",
                        null
                )
        );

        user = userRepository.saveAndFlush(
                new User(
                        "Test User",
                        USER_EMAIL,
                        "test-password-hash",
                        UserRole.TEACHER,
                        "52998224725"
                )
        );
    }

    @Test
    void shouldPersistMembershipWithCompositeId() {
        InstitutionMembership membership = createMembership();

        InstitutionMembershipId id = new InstitutionMembershipId(institution.getId(), user.getId());

        entityManager.clear();

        InstitutionMembership savedMembership = membershipRepository.findById(id).orElseThrow();

        assertThat(savedMembership.getId()).isEqualTo(membership.getId());
        assertThat(savedMembership.getRole()).isEqualTo(UserRole.TEACHER);
        assertThat(savedMembership.isActive()).isTrue();
        assertThat(savedMembership.getCreatedAt()).isNotNull();
        assertThat(savedMembership.getUpdatedAt()).isNotNull();
    }

    @Test
    void shouldFindActiveMembershipByEmail() {
        createMembership();

        var memberships = membershipRepository.findActiveByUserEmail(USER_EMAIL);

        assertThat(memberships).hasSize(1);
        assertThat(memberships.getFirst().getId().getInstitutionId()).isEqualTo(institution.getId());
    }

    @Test
    void shouldIgnoreEmailCase() {
        createMembership();

        var memberships = membershipRepository.findActiveByUserEmail("MEMBERSHIP@EXAMPLE.COM");

        assertThat(memberships).hasSize(1);
    }

    @Test
    void shouldFindMembershipByEmailAndInstitution() {
        createMembership();

        var membership = membershipRepository.findActiveByUserEmailAndInstitutionId(USER_EMAIL, institution.getId());

        assertThat(membership).isPresent();
        assertThat(membership.orElseThrow().getId().getUserId()).isEqualTo(user.getId());
    }

    @Test
    void shouldRejectUnknownInstitution() {
        createMembership();

        var membership = membershipRepository.findActiveByUserEmailAndInstitutionId(USER_EMAIL, UUID.randomUUID());

        assertThat(membership).isEmpty();
    }

    @Test
    void shouldIgnoreInactiveMembership() {
        InstitutionMembership membership = createMembership();

        membership.deactivate();
        membershipRepository.saveAndFlush(membership);

        assertThat(membershipRepository.findActiveByUserEmail(USER_EMAIL)).isEmpty();
        assertThat(membershipRepository.findActiveByUserEmailAndInstitutionId(USER_EMAIL, institution.getId())).isEmpty();
    }

    @Test
    void shouldIgnoreInactiveUser() {
        createMembership();

        entityManager.createQuery("""
                UPDATE User account
                SET account.active = false
                WHERE account.id = :userId
                """)
                .setParameter("userId", user.getId())
                .executeUpdate();

        entityManager.clear();

        assertThat(membershipRepository.findActiveByUserEmail(USER_EMAIL)).isEmpty();

        assertThat(membershipRepository.findActiveByUserEmailAndInstitutionId(USER_EMAIL, institution.getId())).isEmpty();
    }

    @Test
    void shouldRestoreDeactivatedMembership() {
        InstitutionMembership membership = createMembership();

        membership.deactivate();
        membershipRepository.saveAndFlush(membership);

        membership.activate();
        membershipRepository.saveAndFlush(membership);

        assertThat(membershipRepository.findActiveByUserEmail(USER_EMAIL)).hasSize(1);
    }

    @Test
    void shouldAllowInstitutionRoleDifferentFromAccountRole() {
        InstitutionMembership membership = createMembership();

        membership.changeRole(UserRole.PEDAGOGICAL_COORDINATOR);
        membershipRepository.saveAndFlush(membership);

        entityManager.clear();

        InstitutionMembership updatedMembership = membershipRepository
                .findById(membership.getId())
                .orElseThrow();

        assertThat(updatedMembership.getRole()).isEqualTo(UserRole.PEDAGOGICAL_COORDINATOR);
        assertThat(updatedMembership.getUser().getRole()).isEqualTo(UserRole.TEACHER);
    }

    private InstitutionMembership createMembership() {
        return membershipRepository.saveAndFlush(new InstitutionMembership(institution, user, UserRole.TEACHER));
    }
}