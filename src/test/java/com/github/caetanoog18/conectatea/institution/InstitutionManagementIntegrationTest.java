package com.github.caetanoog18.conectatea.institution;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.institution.domain.Institution;
import com.github.caetanoog18.conectatea.institution.infrastructure.InstitutionRepository;
import com.github.caetanoog18.conectatea.support.TestCpf;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=" +
                "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.platform.admin-email=owner@example.org",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf="
})
@AutoConfigureMockMvc
@Transactional
class InstitutionManagementIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InstitutionRepository institutionRepository;

    @Autowired
    private JdbcTemplate database;

    @Autowired
    private JwtDecoder decoder;

    @BeforeEach
    void prepareAccounts() {
        insertAccount("owner", "ADMINISTRATOR");
        insertAccount("teacher", "TEACHER");
        insertAccount("local", "ADMINISTRATOR");
    }

    private void insertAccount(String name, String role) {
        database.update("""
                INSERT INTO users (id, full_name, email, password_hash, role, cpf)
                VALUES (gen_random_uuid(), ?, ?, 'test-hash', ?, ?)
                """, name, name + "@example.org", role, TestCpf.next());
    }

    private RequestPostProcessor actor(String name, String role) {
        return jwt().jwt(token -> token.subject(name + "@example.org"))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private UUID createSecondSchool() throws Exception {
        persistInstitution();
        String body = mockMvc.perform(post("/api/institution")
                        .with(actor("owner", "ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRequestBody()
                                .replace("Escola ConectaTEA", "Beta")
                                .replace("12.345.678/0001-90", "98.765.432/0001-10")
                                .replace("CONTATO@CONECTATEA.COM", "beta@example.org")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    @Test
    void shouldLimitDirectoryAndRequireExplicitMembership() throws Exception {
        UUID school = createSecondSchool();
        mockMvc.perform(get("/api/me/institutions").with(actor("teacher", "TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.platformAdmin").value(false))
                .andExpect(jsonPath("$.schools.length()").value(1));
        mockMvc.perform(post("/api/me/institutions/{id}/select", school)
                        .with(actor("teacher", "TEACHER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/institution").with(actor("owner", "ADMINISTRATOR")))
                .andExpect(status().isForbidden());
        for (int attempt = 0; attempt < 2; attempt++) {
            mockMvc.perform(post("/api/me/institutions/{id}/members", school)
                            .with(actor("owner", "ADMINISTRATOR"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"teacher@example.org"}
                                    """))
                    .andExpect(status().isNoContent());
        }
        mockMvc.perform(get("/api/me/institutions").with(actor("teacher", "TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schools.length()").value(2));
    }

    @Test
    void shouldRestrictPlatformActions() throws Exception {
        UUID school = persistInstitution().getId();
        database.update("""
                INSERT INTO institution_memberships (institution_id, user_id, role)
                SELECT ?, id, role FROM users WHERE email = 'local@example.org'
                """, school);
        mockMvc.perform(post("/api/institution")
                        .with(actor("local", "ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRequestBody()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/me/institutions/{id}/members", school)
                        .with(actor("local", "ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"teacher@example.org"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldKeepExpirationAndCheckMembershipOnEveryAccess() throws Exception {
        UUID school = createSecondSchool();
        Instant deadline = Instant.now().plusSeconds(300).truncatedTo(ChronoUnit.SECONDS);
        String body = mockMvc.perform(post("/api/me/institutions/{id}/select", school)
                        .with(jwt().jwt(token -> token.subject("owner@example.org")
                                .claim("roles", List.of("ADMINISTRATOR"))
                                .claim("token_version", 0L)
                                .expiresAt(deadline))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String token = JsonPath.read(body, "$.accessToken");
        assertThat(decoder.decode(token).getExpiresAt()).isEqualTo(deadline);
        mockMvc.perform(get("/api/institution").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Beta"));
        database.update("UPDATE institution_memberships SET active = false WHERE institution_id = ?", school);
        mockMvc.perform(get("/api/institution").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void administratorShouldCreateInstitution() throws Exception {
        mockMvc.perform(
                        post("/api/institution")
                                .with(actor("owner", "ADMINISTRATOR"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(createRequestBody())
                )
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.name")
                        .value("Escola ConectaTEA"))
                .andExpect(jsonPath("$.taxId")
                        .value("12345678000190"))
                .andExpect(jsonPath("$.email")
                        .value("contato@conectatea.com"))
                .andExpect(jsonPath("$.state").value("SC"))
                .andExpect(jsonPath("$.postalCode")
                        .value("89000000"));

        assertThat(institutionRepository.count()).isEqualTo(1);
    }

    @Test
    void teacherShouldNotCreateInstitution() throws Exception {
        mockMvc.perform(
                        post("/api/institution")
                                .with(actor("teacher", "TEACHER"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(createRequestBody())
                )
                .andExpect(status().isForbidden());

        assertThat(institutionRepository.count()).isZero();
    }

    @Test
    void authenticatedUserShouldFindInstitution() throws Exception {
        persistInstitution();

        mockMvc.perform(
                        get("/api/institution")
                                .with(actor("teacher", "TEACHER"))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name")
                        .value("Escola ConectaTEA"))
                .andExpect(jsonPath("$.city").value("Blumenau"))
                .andExpect(jsonPath("$.state").value("SC"));
    }

    @Test
    void administratorShouldUpdateInstitution() throws Exception {
        persistInstitution();

        String updateRequest = """
                {
                  "name": "Escola ConectaTEA Atualizada",
                  "taxId": "12.345.678/0001-90",
                  "email": "novo@conectatea.com",
                  "phone": "(47) 99999-9999",
                  "street": "Rua XV de Novembro",
                  "addressNumber": "200",
                  "complement": "Bloco B",
                  "district": "Centro",
                  "city": "Blumenau",
                  "state": "sc",
                  "postalCode": "89010-000"
                }
                """;

        mockMvc.perform(
                        put("/api/institution")
                                .with(actor("owner", "ADMINISTRATOR"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(updateRequest)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name")
                        .value("Escola ConectaTEA Atualizada"))
                .andExpect(jsonPath("$.email")
                        .value("novo@conectatea.com"))
                .andExpect(jsonPath("$.phone")
                        .value("47999999999"))
                .andExpect(jsonPath("$.postalCode")
                        .value("89010000"));

        Institution updated = institutionRepository
                .findFirstByOrderByCreatedAtAsc()
                .orElseThrow();

        assertThat(updated.getName())
                .isEqualTo("Escola ConectaTEA Atualizada");
        assertThat(updated.getEmail())
                .isEqualTo("novo@conectatea.com");
    }

    @Test
    void duplicateTaxIdShouldBeRejected() throws Exception {
        persistInstitution();

        mockMvc.perform(
                        post("/api/institution")
                                .with(actor("owner", "ADMINISTRATOR"))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(createRequestBody())
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title")
                        .value("Institution already exists"));
    }

    @Test
    void missingInstitutionShouldReturnNotFound() throws Exception {
        mockMvc.perform(
                        get("/api/institution")
                                .with(actor("teacher", "TEACHER"))
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title")
                        .value("Institution not found"));
    }

    @Test
    void unauthenticatedRequestShouldBeRejected() throws Exception {
        mockMvc.perform(get("/api/institution"))
                .andExpect(status().isUnauthorized());
    }

    private Institution persistInstitution() {
        Institution institution = new Institution(
                "Escola ConectaTEA",
                "12.345.678/0001-90",
                "contato@conectatea.com",
                "(47) 3333-4444",
                "Rua das Flores",
                "100",
                null,
                "Centro",
                "Blumenau",
                "SC",
                "89000-000"
        );

        Institution saved = institutionRepository.saveAndFlush(institution);
        database.update("""
                INSERT INTO institution_memberships (institution_id, user_id, role)
                SELECT ?, id, role FROM users WHERE email IN ('owner@example.org', 'teacher@example.org')
                """, saved.getId());
        return saved;
    }

    private static String createRequestBody() {
        return """
                {
                  "name": "Escola ConectaTEA",
                  "taxId": "12.345.678/0001-90",
                  "email": "CONTATO@CONECTATEA.COM",
                  "phone": "(47) 3333-4444",
                  "street": "Rua das Flores",
                  "addressNumber": "100",
                  "complement": null,
                  "district": "Centro",
                  "city": "Blumenau",
                  "state": "sc",
                  "postalCode": "89000-000"
                }
                """;
    }
}