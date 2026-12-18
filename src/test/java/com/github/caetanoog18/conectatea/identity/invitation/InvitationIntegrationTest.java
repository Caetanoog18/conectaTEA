package com.github.caetanoog18.conectatea.identity.invitation;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.audit.domain.AuditAction;
import com.github.caetanoog18.conectatea.audit.domain.AuditOutcome;
import com.github.caetanoog18.conectatea.audit.infrastructure.AuditEventRepository;
import com.github.caetanoog18.conectatea.identity.infrastructure.UserRepository;
import com.github.caetanoog18.conectatea.support.RegistrationIntegrationSupport;
import com.github.caetanoog18.conectatea.support.SecondSchool;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import jakarta.servlet.http.Cookie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;


@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf="
})
@AutoConfigureMockMvc
@Transactional
class InvitationIntegrationTest extends RegistrationIntegrationSupport {
    private static final String EMAIL = "invited@example.org";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate database;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private InvitationTokenService tokens;

    @Autowired
    private AuditEventRepository audit;

    @MockitoBean
    private InvitationMailService mail;

    @Test
    void shouldSendInvitationWithoutCreatingAccount() throws Exception {
        String token = sendInvitation();

        assertThat(users.existsByEmailIgnoreCase(EMAIL)).isFalse();

        String storedHash = database.queryForObject("""
                SELECT token_hash
                FROM user_invitations
                WHERE email = ?
                """,
                String.class,
                EMAIL
        );

        assertThat(storedHash)
                .isEqualTo(tokens.hash(token))
                .isNotEqualTo(token);
    }

    @Test
    void shouldCreateAccountAndMembership() throws Exception {
        String token = sendInvitation();

        var result = mockMvc.perform(
                        post("/api/invitations/accept")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(registration(token))
                )
                .andExpect(status().isNoContent())
                .andReturn();

        var user = users.findByEmailIgnoreCase(EMAIL)
                .orElseThrow();

        assertThat(user.getRole().name()).isEqualTo("TEACHER");

        assertThat(passwordEncoder.matches(
                "StrongPassword123!",
                user.getPasswordHash()
        )).isTrue();

        Long memberships = database.queryForObject("""
                SELECT COUNT(*)
                FROM institution_memberships m
                JOIN user_invitations i
                  ON i.institution_id = m.institution_id
                WHERE m.user_id = ?
                  AND i.email = ?
                  AND i.accepted_at IS NOT NULL
                """,
                Long.class,
                user.getId(),
                EMAIL
        );

        assertThat(memberships).isEqualTo(1L);

        UUID requestId = UUID.fromString(
                result.getResponse().getHeader("X-Request-ID")
        );

        var event = audit
                .findAllByRequestIdOrderByOccurredAtAscIdAsc(requestId)
                .getFirst();

        assertThat(event.getAction()).isEqualTo(AuditAction.USER_CREATE);
        assertThat(event.getOutcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(event.getResourceId()).isEqualTo(user.getId());
    }

    @Test
    void shouldRejectReusedInvitation() throws Exception {
        String token = sendInvitation();

        mockMvc.perform(
                post("/api/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration(token))
        ).andExpect(status().isNoContent());

        mockMvc.perform(
                post("/api/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration(token))
        ).andExpect(status().isGone());
    }

    @Test
    void shouldRejectExpiredInvitation() throws Exception {
        String token = sendInvitation();

        database.update("""
                UPDATE user_invitations
                SET created_at = CURRENT_TIMESTAMP - INTERVAL '2 days',
                    expires_at = CURRENT_TIMESTAMP - INTERVAL '1 day'
                WHERE email = ?
                """,
                EMAIL
        );

        mockMvc.perform(
                post("/api/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration(token))
        ).andExpect(status().isGone());

        assertThat(users.existsByEmailIgnoreCase(EMAIL)).isFalse();
    }

    @Test
    void shouldRejectUnknownInvitation() throws Exception {
        mockMvc.perform(
                post("/api/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration(tokens.generate()))
        ).andExpect(status().isGone());
    }

    @Test
    void shouldInvalidatePreviousInvitation() throws Exception {
        String firstToken = sendInvitation();

        mockMvc.perform(
                post("/api/invitations")
                        .with(administrator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invitation())
        ).andExpect(status().isNoContent());

        verify(mail, times(2)).send(any(), any());

        mockMvc.perform(
                post("/api/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration(firstToken))
        ).andExpect(status().isGone());
    }

    @Test
    void shouldRejectInvitationFromTeacher() throws Exception {
        mockMvc.perform(
                post("/api/invitations")
                        .with(jwt()
                                .jwt(token ->
                                        token.subject("TEACHER@example.org")
                                )
                                .authorities(
                                        new SimpleGrantedAuthority(
                                                "ROLE_TEACHER"
                                        )
                                )
                        )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invitation())
        ).andExpect(status().isForbidden());
    }

    @Test
    void shouldRequireAuthenticationToSendInvitation() throws Exception {
        mockMvc.perform(
                post("/api/invitations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invitation())
        ).andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectInvalidCpf() throws Exception {
        String token = sendInvitation();

        mockMvc.perform(
                post("/api/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                registration(token)
                                        .replace("52998224725", "11111111111")
                        )
        ).andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectShortPassword() throws Exception {
        String token = sendInvitation();

        mockMvc.perform(
                post("/api/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                registration(token)
                                        .replace("StrongPassword123!", "abc")
                        )
        ).andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnGoneForExpiredInvitationWithInvalidSessionCookie() throws Exception {
        String token = sendInvitation();

        database.update("""
            UPDATE user_invitations
            SET created_at = CURRENT_TIMESTAMP - INTERVAL '2 days',
                expires_at = CURRENT_TIMESTAMP - INTERVAL '1 day'
            WHERE email = ?
            """,
                EMAIL
        );

        mockMvc.perform(
                        post("/api/invitations/accept")
                                .cookie(new Cookie("ct-access", "expired-session"))
                                .header("X-Session-Context", "restore")
                                .header("Sec-Fetch-Site", "same-origin")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(registration(token))
                )
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.status").value(410))
                .andExpect(jsonPath("$.detail")
                        .value("Invitation is invalid or expired"));

        assertThat(users.existsByEmailIgnoreCase(EMAIL)).isFalse();
    }

    @Test
    void shouldRestrictAccountToInvitingSchool() throws Exception {
        String token = sendInvitation();

        UUID otherSchool = SecondSchool.create(database);

        mockMvc.perform(
                post("/api/invitations/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration(token))
        ).andExpect(status().isNoContent());

        var user = users.findByEmailIgnoreCase(EMAIL)
                .orElseThrow();

        Long count = database.queryForObject("""
                SELECT COUNT(*)
                FROM institution_memberships
                WHERE institution_id = ?
                  AND user_id = ?
                """,
                Long.class,
                otherSchool,
                user.getId()
        );

        assertThat(count).isZero();
    }

    private String sendInvitation() throws Exception {
        mockMvc.perform(
                post("/api/invitations")
                        .with(administrator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invitation())
        ).andExpect(status().isNoContent());

        ArgumentCaptor<String> token =
                ArgumentCaptor.forClass(String.class);

        verify(mail).send(any(Invitation.class), token.capture());

        return token.getValue();
    }

    private RequestPostProcessor administrator() {
        return jwt()
                .jwt(token -> token.subject("ADMINISTRATOR@example.org"))
                .authorities(
                        new SimpleGrantedAuthority("ROLE_ADMINISTRATOR")
                );
    }

    private String invitation() {
        return """
                {
                  "email": "invited@example.org",
                  "role": "TEACHER"
                }
                """;
    }

    private String registration(String token) {
        return """
                {
                  "token": "%s",
                  "fullName": "Maria da Silva",
                  "cpf": "52998224725",
                  "password": "StrongPassword123!"
                }
                """.formatted(token);
    }
}