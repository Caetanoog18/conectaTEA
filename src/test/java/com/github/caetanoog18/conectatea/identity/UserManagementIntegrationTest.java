package com.github.caetanoog18.conectatea.identity;

import org.springframework.test.web.servlet.request.RequestPostProcessor;
import com.github.caetanoog18.conectatea.support.RegistrationIntegrationSupport;
import org.springframework.jdbc.core.JdbcTemplate;
import com.github.caetanoog18.conectatea.support.SecondSchool;
import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.identity.infrastructure.UserRepository;
import com.github.caetanoog18.conectatea.audit.domain.AuditAction;
import com.github.caetanoog18.conectatea.audit.domain.AuditOutcome;
import com.github.caetanoog18.conectatea.audit.infrastructure.AuditEventRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import java.util.UUID;


@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=" +
                "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf="
})
@AutoConfigureMockMvc
@Transactional
class UserManagementIntegrationTest extends RegistrationIntegrationSupport {
    @Autowired
    private JdbcTemplate database;

    private RequestPostProcessor administrator() {
        return jwt().jwt(token -> token.subject("ADMINISTRATOR@example.org"))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMINISTRATOR"));
    }

    @Test
    void shouldHideUsersOutsideTheSchool() throws Exception {
        UUID otherSchool = SecondSchool.create(database);
        UUID teacher = userRepository.findByEmailIgnoreCase("TEACHER@example.org").orElseThrow().getId();
        database.update("UPDATE institution_memberships SET institution_id = ? WHERE user_id = ?",
                otherSchool, teacher);

        mockMvc.perform(get("/api/users").with(administrator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get("/api/users/{id}", teacher).with(administrator()))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/users/{id}/status", teacher).with(administrator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deactivationShouldPreserveTheOtherMembership() throws Exception {
        UUID teacher = userRepository.findByEmailIgnoreCase("TEACHER@example.org").orElseThrow().getId();
        UUID otherSchool = SecondSchool.addMember(database, teacher);

        mockMvc.perform(patch("/api/users/{id}/status", teacher).with(administrator())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        assertThat(database.queryForObject("""
                SELECT active FROM institution_memberships WHERE institution_id = ? AND user_id = ?
                """, Boolean.class, otherSchool, teacher)).isTrue();
        assertThat(database.queryForObject("SELECT active FROM users WHERE id = ?", Boolean.class, teacher))
                .isTrue();
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuditEventRepository auditEventRepository;

    @Test
    void administratorShouldCreateUser() throws Exception {
        String requestBody = """
                {
                  "fullName": "Maria da Silva",
                  "email": "maria@conectatea.com",
                  "password": "StrongPassword123!",
                  "role": "TEACHER",
                  "cpf": "52998224725"
                }
                """;

        MvcResult result = mockMvc.perform(
                        post("/api/users")
                                .with(administrator())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("maria@conectatea.com"))
                .andExpect(jsonPath("$.role").value("TEACHER"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(header().exists("X-Request-ID"))
                .andReturn();

        var savedUser = userRepository.findByEmailIgnoreCase("maria@conectatea.com").orElseThrow();

        assertThat(database.queryForObject("""
                SELECT COUNT(*) FROM institution_memberships WHERE user_id = ? AND active
                """, Long.class, savedUser.getId())).isEqualTo(1L);
        assertThat(savedUser.getPasswordHash()).isNotEqualTo("StrongPassword123!");
        assertThat(passwordEncoder.matches("StrongPassword123!", savedUser.getPasswordHash())).isTrue();

        String requestIdHeader = result.getResponse().getHeader("X-Request-ID");

        assertThat(requestIdHeader).isNotBlank();

        UUID requestId = UUID.fromString(requestIdHeader);

        var auditEvent = auditEventRepository.findAllByRequestIdOrderByOccurredAtAscIdAsc(requestId).getFirst();

        assertThat(auditEvent.getAction()).isEqualTo(AuditAction.USER_CREATE);
        assertThat(auditEvent.getOutcome()).isEqualTo(AuditOutcome.SUCCESS);
        assertThat(auditEvent.getResourceId()).isEqualTo(savedUser.getId());
    }

    @Test
    void teacherShouldNotCreateUser() throws Exception {
        String requestBody = """
                {
                  "fullName": "Maria da Silva",
                  "email": "maria@conectatea.com",
                  "password": "StrongPassword123!",
                  "role": "TEACHER",
                  "cpf": "52998224725"
                }
                """;

        mockMvc.perform(
                        post("/api/users")
                                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_TEACHER")))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(requestBody))
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedRequestShouldBeRejected() throws Exception {
        String requestBody = """
                {
                  "fullName": "Maria da Silva",
                  "email": "maria@conectatea.com",
                  "password": "StrongPassword123!",
                  "role": "TEACHER",
                  "cpf": "52998224725"
                }
                """;

        mockMvc.perform(post("/api/users").contentType(MediaType.APPLICATION_JSON).content(requestBody))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void statusUpdateWithoutActiveShouldBeRejected() throws Exception {
        mockMvc.perform(
                        patch("/api/users/{userId}/status", UUID.randomUUID())
                                .with(administrator())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isBadRequest());
    }
}