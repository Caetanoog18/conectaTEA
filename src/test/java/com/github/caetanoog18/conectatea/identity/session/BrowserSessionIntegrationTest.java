package com.github.caetanoog18.conectatea.identity.session;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.support.TestCpf;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.net.HttpCookie;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.security.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf=",
        "app.cookie.secure=true"
})
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
@Transactional
class BrowserSessionIntegrationTest {

    private static final String CONTEXT = "X-Session-Context";

    private static final String BODY = """
            {
                "email": "session@example.org",
                "password": "Session!Test43"
            }
            """;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate database;

    @Autowired
    private PasswordEncoder encoder;

    @BeforeEach
    void createAccount() {
        database.update("""
                INSERT INTO users (
                    id,
                    full_name,
                    email,
                    password_hash,
                    role,
                    cpf
                )
                VALUES (
                    gen_random_uuid(),
                    'Session user',
                    'session@example.org',
                    ?,
                    'TEACHER',
                    ?
                )
                """,
                encoder.encode("Session!Test43"),
                TestCpf.next()
        );
    }

    private MockHttpServletResponse login() throws Exception {
        return mvc.perform(
                        post("/api/session/login")
                                .header(CONTEXT, "restore")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(BODY)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").doesNotExist())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn()
                .getResponse();
    }

    private Cookie cookie(
            MockHttpServletResponse response,
            String name
    ) {
        return response.getHeaders(HttpHeaders.SET_COOKIE)
                .stream()
                .flatMap(value -> HttpCookie.parse(value).stream())
                .filter(value -> name.equals(value.getName()))
                .map(value -> new Cookie(name, value.getValue()))
                .findFirst()
                .orElseThrow();
    }

    private String context(
            MockHttpServletResponse response
    ) throws Exception {
        return JsonPath.read(
                response.getContentAsString(),
                "$.contextId"
        );
    }

    @Test
    void shouldUseBcryptAndRejectAnExpiredSession() throws Exception {
        String hash = database.queryForObject("""
                SELECT password_hash
                FROM users
                WHERE email = 'session@example.org'
                """,
                String.class
        );

        assertThat(hash)
                .startsWith("$2")
                .doesNotContain("Session!Test43");

        assertThat(
                encoder.matches("Session!Test43", hash)
        ).isTrue();

        var first = login();

        database.update("""
                UPDATE browser_sessions
                SET expires_at = now() - interval '1 second'
                """);

        mvc.perform(
                        post("/api/session/refresh")
                                .header(CONTEXT, "restore")
                                .cookie(cookie(first, "ct-refresh"))
                )
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldProtectCookiesAndRotateOnlyOnce() throws Exception {
        var first = login();

        assertThat(first.getHeaders(HttpHeaders.SET_COOKIE))
                .hasSize(2)
                .allSatisfy(value ->
                        assertThat(value).contains(
                                "HttpOnly",
                                "Secure",
                                "SameSite=Strict"
                        )
                );

        var refresh = cookie(first, "ct-refresh");

        var second = mvc.perform(
                        post("/api/session/refresh")
                                .header(CONTEXT, context(first))
                                .cookie(refresh)
                )
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();

        assertThat(cookie(second, "ct-refresh").getValue())
                .isNotEqualTo(refresh.getValue());

        mvc.perform(
                        get("/api/session/current")
                                .header(CONTEXT, "restore")
                                .cookie(cookie(first, "ct-access"))
                )
                .andExpect(status().isUnauthorized());

        mvc.perform(
                        post("/api/session/refresh")
                                .header(CONTEXT, context(first))
                                .cookie(refresh)
                )
                .andExpect(status().isUnauthorized());

        mvc.perform(
                        get("/api/session/current")
                                .header(CONTEXT, "restore")
                                .cookie(cookie(second, "ct-access"))
                )
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRequireCustomHeaderAndSameOrigin() throws Exception {
        mvc.perform(
                        post("/api/session/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(BODY)
                )
                .andExpect(status().isForbidden());

        mvc.perform(
                        post("/api/session/login")
                                .header(CONTEXT, "restore")
                                .header("Sec-Fetch-Site", "cross-site")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(BODY)
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldRevokeBothCredentialsOnLogout() throws Exception {
        var first = login();
        var refresh = cookie(first, "ct-refresh");

        mvc.perform(
                        post("/api/session/logout")
                                .header(CONTEXT, context(first))
                                .cookie(refresh)
                )
                .andExpect(status().isNoContent());

        mvc.perform(
                        get("/api/session/current")
                                .header(CONTEXT, "restore")
                                .cookie(cookie(first, "ct-access"))
                )
                .andExpect(status().isUnauthorized());

        mvc.perform(
                        post("/api/session/refresh")
                                .header(CONTEXT, "restore")
                                .cookie(refresh)
                )
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldRejectAnotherSchoolAndStaleTab() throws Exception {
        UUID school = UUID.randomUUID();

        database.update("""
                INSERT INTO institutions (
                    id,
                    name,
                    email,
                    city,
                    state
                )
                VALUES (
                    ?,
                    'Alpha',
                    'alpha@example.org',
                    'Blumenau',
                    'SC'
                )
                """,
                school
        );

        database.update("""
                INSERT INTO institution_memberships (
                    institution_id,
                    user_id,
                    role
                )
                SELECT ?, id, role
                FROM users
                WHERE email = 'session@example.org'
                """,
                school
        );

        var first = login();
        var access = cookie(first, "ct-access");

        mvc.perform(
                        post(
                                "/api/session/schools/{id}",
                                UUID.randomUUID()
                        )
                                .header(CONTEXT, context(first))
                                .cookie(access)
                )
                .andExpect(status().isForbidden());

        var selected = mvc.perform(
                        post("/api/session/schools/{id}", school)
                                .header(CONTEXT, context(first))
                                .cookie(access)
                )
                .andExpect(status().isOk())
                .andReturn()
                .getResponse();

        mvc.perform(
                        get("/api/institution")
                                .header(CONTEXT, context(first))
                                .cookie(access)
                )
                .andExpect(status().isConflict());

        mvc.perform(
                        get("/api/institution")
                                .header(CONTEXT, context(selected))
                                .cookie(access)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Alpha"));

        database.update("""
                UPDATE institution_memberships
                SET active = false
                WHERE institution_id = ?
                """,
                school
        );

        mvc.perform(
                        get("/api/institution")
                                .header(CONTEXT, context(selected))
                                .cookie(access)
                )
                .andExpect(status().isUnauthorized());
    }
}