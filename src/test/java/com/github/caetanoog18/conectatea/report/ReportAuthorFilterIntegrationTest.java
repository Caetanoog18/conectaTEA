package com.github.caetanoog18.conectatea.report;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.careteam.domain.StudentProfessionalLink;
import com.github.caetanoog18.conectatea.careteam.infrastructure.StudentProfessionalLinkRepository;
import com.github.caetanoog18.conectatea.consent.domain.ConsentPurpose;
import com.github.caetanoog18.conectatea.consent.domain.ConsentTerm;
import com.github.caetanoog18.conectatea.consent.infrastructure.ConsentTermRepository;
import com.github.caetanoog18.conectatea.guardian.domain.GuardianRelationship;
import com.github.caetanoog18.conectatea.guardian.domain.StudentGuardian;
import com.github.caetanoog18.conectatea.guardian.infrastructure.GuardianRepository;
import com.github.caetanoog18.conectatea.guardian.infrastructure.StudentGuardianRepository;
import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.identity.infrastructure.UserRepository;
import com.github.caetanoog18.conectatea.observation.domain.Observation;
import com.github.caetanoog18.conectatea.observation.infrastructure.ObservationRepository;
import com.github.caetanoog18.conectatea.student.domain.Student;
import com.github.caetanoog18.conectatea.student.infrastructure.StudentRepository;
import com.github.caetanoog18.conectatea.support.CryptoFixtures;
import com.github.caetanoog18.conectatea.support.TestCpf;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf="
})
@AutoConfigureMockMvc
@Transactional
@Sql("/school.sql")
class ReportAuthorFilterIntegrationTest {

    private static final Instant FROM =
            Instant.parse("2026-01-01T00:00:00Z");

    private static final Instant TO =
            Instant.parse("2026-02-01T00:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CryptoFixtures fx;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private GuardianRepository guardianRepository;

    @Autowired
    private StudentGuardianRepository guardianLinkRepository;

    @Autowired
    private StudentProfessionalLinkRepository professionalLinkRepository;

    @Autowired
    private ConsentTermRepository consentRepository;

    @Autowired
    private ObservationRepository observationRepository;

    private User administrator;

    private User teacher;

    private User aeeTeacher;

    private User physician;

    private Student student;

    @BeforeEach
    void setUp() {

        administrator = createUser(
                UserRole.ADMINISTRATOR
        );

        teacher = createUser(
                UserRole.TEACHER
        );

        aeeTeacher = createUser(
                UserRole.AEE_TEACHER
        );

        physician = createUser(
                UserRole.PHYSICIAN
        );

        student = createStudent();

        var guardian = guardianRepository.saveAndFlush(
                fx.guardian(
                        "Responsavel Teste",
                        TestCpf.next(),
                        "guardian-" + UUID.randomUUID()
                                + "@example.com",
                        "00000000000",
                        null
                )
        );

        var guardianLink = guardianLinkRepository.saveAndFlush(
                new StudentGuardian(
                        student,
                        guardian,
                        GuardianRelationship.LEGAL_GUARDIAN,
                        true,
                        false
                )
        );

        linkProfessional(teacher);

        linkProfessional(aeeTeacher);

        linkProfessional(physician);

        consentRepository.saveAndFlush(
                new ConsentTerm(
                        guardianLink,
                        Set.of(
                                ConsentPurpose.EDUCATIONAL_SUPPORT,
                                ConsentPurpose.MULTIPROFESSIONAL_MONITORING,
                                ConsentPurpose.INFORMATION_SHARING_WITH_CARE_TEAM,
                                ConsentPurpose.REPORT_GENERATION
                        ),
                        "test-1.0",
                        Instant.now().minusSeconds(60),
                        LocalDate.now(ZoneOffset.UTC)
                                .plusDays(30),
                        administrator.getId()
                )
        );

        saveEducationalObservation(
                student,
                teacher,
                "Registro professor regular",
                FROM.plusSeconds(60)
        );

        saveEducationalObservation(
                student,
                aeeTeacher,
                "Registro professor AEE",
                FROM.plusSeconds(120)
        );
    }

    @Test
    void shouldFilterRegularTeachers() throws Exception {

        mockMvc.perform(
                        request("TEACHER", false)
                                .with(jwt().jwt(token ->
                                        token.subject(
                                                teacher.getEmail()
                                        )))
                )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.authorProfile")
                                .value("TEACHER")
                )
                .andExpect(
                        jsonPath("$.totalObservations")
                                .value(1)
                )
                .andExpect(
                        jsonPath("$.observations[0].title")
                                .value("Registro professor regular")
                );
    }

    @Test
    void shouldFilterAeeTeachers() throws Exception {

        mockMvc.perform(
                        request("AEE_TEACHER", false)
                                .with(jwt().jwt(token ->
                                        token.subject(
                                                teacher.getEmail()
                                        )))
                )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.totalObservations")
                                .value(1)
                )
                .andExpect(
                        jsonPath("$.observations[0].title")
                                .value("Registro professor AEE")
                );
    }

    @Test
    void shouldIncludeBothTeacherProfiles() throws Exception {

        mockMvc.perform(
                        request("ALL_TEACHERS", false)
                                .with(jwt().jwt(token ->
                                        token.subject(
                                                teacher.getEmail()
                                        )))
                )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.authorProfile")
                                .value("ALL_TEACHERS")
                )
                .andExpect(
                        jsonPath("$.totalObservations")
                                .value(2)
                )
                .andExpect(
                        jsonPath("$.observations.length()")
                                .value(2)
                );
    }

    @Test
    void physicianShouldGenerateTeacherReportWithValidConsent()
            throws Exception {

        mockMvc.perform(
                        request("ALL_TEACHERS", false)
                                .with(jwt().jwt(token ->
                                        token.subject(
                                                physician.getEmail()
                                        )))
                )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.totalObservations")
                                .value(2)
                )
                .andExpect(
                        jsonPath("$.observations[0].title")
                                .value("Registro professor regular")
                )
                .andExpect(
                        jsonPath("$.observations[1].title")
                                .value("Registro professor AEE")
                );
    }

    @Test
    void shouldReturnEmptyReportForProfileWithoutRecords()
            throws Exception {

        mockMvc.perform(
                        request("PSYCHOLOGIST", false)
                                .with(jwt().jwt(token ->
                                        token.subject(
                                                teacher.getEmail()
                                        )))
                )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.totalObservations")
                                .value(0)
                )
                .andExpect(
                        jsonPath("$.observations.length()")
                                .value(0)
                );
    }

    @Test
    void shouldRespectPeriodBoundaries() throws Exception {

        saveEducationalObservation(
                student,
                teacher,
                "Registro anterior",
                FROM.minusSeconds(1)
        );

        saveEducationalObservation(
                student,
                teacher,
                "Registro limite final",
                TO
        );

        saveEducationalObservation(
                student,
                teacher,
                "Registro limite inicial",
                FROM
        );

        mockMvc.perform(
                        request("TEACHER", false)
                                .with(jwt().jwt(token ->
                                        token.subject(
                                                teacher.getEmail()
                                        )))
                )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.totalObservations")
                                .value(2)
                )
                .andExpect(
                        jsonPath("$.observations[0].title")
                                .value("Registro limite inicial")
                );
    }

    @Test
    void shouldNotIncludeAnotherStudentObservations()
            throws Exception {

        Student anotherStudent = createStudent();

        saveEducationalObservation(
                anotherStudent,
                teacher,
                "Registro de outro estudante",
                FROM.plusSeconds(300)
        );

        mockMvc.perform(
                        request("ALL_TEACHERS", false)
                                .with(jwt().jwt(token ->
                                        token.subject(
                                                teacher.getEmail()
                                        )))
                )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.totalObservations")
                                .value(2)
                );
    }

    @Test
    void shouldPreserveBehaviorWithoutFilter()
            throws Exception {

        mockMvc.perform(
                        request(null, false)
                                .with(jwt().jwt(token ->
                                        token.subject(
                                                teacher.getEmail()
                                        )))
                )
                .andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.totalObservations")
                                .value(2)
                );
    }

    @Test
    void shouldRejectUnknownProfile() throws Exception {

        mockMvc.perform(
                        request("INVALID_PROFILE", false)
                                .with(jwt().jwt(token ->
                                        token.subject(
                                                teacher.getEmail()
                                        )))
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldNotAllowAdministratorToBypassAuthorization()
            throws Exception {

        mockMvc.perform(
                        request("ALL_TEACHERS", false)
                                .with(jwt().jwt(token ->
                                        token.subject(
                                                administrator.getEmail()
                                        )))
                )
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectAnonymousFilteredReport()
            throws Exception {

        mockMvc.perform(
                        request("TEACHER", false)
                )
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldGeneratePdfWithSelectedAuthorProfile()
            throws Exception {

        var result = mockMvc.perform(
                        request("TEACHER", true)
                                .with(jwt().jwt(token ->
                                        token.subject(
                                                teacher.getEmail()
                                        )))
                )
                .andExpect(status().isOk())
                .andExpect(
                        content().contentTypeCompatibleWith(
                                MediaType.APPLICATION_PDF
                        )
                )
                .andReturn();

        String text = extractPdfText(
                result.getResponse()
                        .getContentAsByteArray()
        );

        assertThat(text)
                .contains("Professores regulares")
                .contains("Registro professor regular")
                .doesNotContain("Registro professor AEE");
    }

    @Test
    void shouldIdentifyUnfilteredPdf() throws Exception {

        var result = mockMvc.perform(
                        request(null, true)
                                .with(jwt().jwt(token ->
                                        token.subject(
                                                teacher.getEmail()
                                        )))
                )
                .andExpect(status().isOk())
                .andReturn();

        String text = extractPdfText(
                result.getResponse()
                        .getContentAsByteArray()
        );

        assertThat(text)
                .contains("Todos os perfis autorizados")
                .contains("Registro professor regular")
                .contains("Registro professor AEE");
    }

    private MockHttpServletRequestBuilder request(
            String profile,
            boolean pdf
    ) {

        String endpoint = pdf
                ? "/api/me/students/{studentId}/reports/pdf"
                : "/api/me/students/{studentId}/reports";

        String body;

        if (profile == null) {

            body = """
                    {
                      "from": "%s",
                      "to": "%s"
                    }
                    """.formatted(FROM, TO);

        } else {

            body = """
                    {
                      "from": "%s",
                      "to": "%s",
                      "authorProfile": "%s"
                    }
                    """.formatted(FROM, TO, profile);
        }

        return post(
                endpoint,
                student.getId()
        )
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private void linkProfessional(
            User professional
    ) {

        professionalLinkRepository.saveAndFlush(
                new StudentProfessionalLink(
                        student,
                        professional,
                        LocalDate.now(ZoneOffset.UTC)
                                .minusDays(1),
                        administrator.getId()
                )
        );
    }

    private User createUser(
            UserRole role
    ) {

        return userRepository.saveAndFlush(
                new User(
                        "Usuario Teste",
                        "report-" + UUID.randomUUID()
                                + "@example.com",
                        "temporary-password-hash",
                        role,
                        TestCpf.next()
                )
        );
    }

    private Student createStudent() {

        Student saved = studentRepository.saveAndFlush(
                fx.student(
                        "Estudante Teste",
                        null,
                        LocalDate.of(2015, 5, 10),
                        "REPORT-" + UUID.randomUUID(),
                        2026,
                        "5 ano",
                        "Turma Teste",
                        TestCpf.next()
                )
        );

        entityManager.refresh(saved);

        return saved;
    }

    private void saveEducationalObservation(
            Student target,
            User author,
            String title,
            Instant occurredAt
    ) {

        observationRepository.saveAndFlush(
                new Observation(
                        target,
                        author,
                        ConsentPurpose.EDUCATIONAL_SUPPORT,
                        title,
                        "Conteudo ficticio para teste",
                        occurredAt
                )
        );
    }

    private String extractPdfText(
            byte[] bytes
    ) throws Exception {

        try (PdfReader reader = new PdfReader(bytes)) {

            PdfTextExtractor extractor =
                    new PdfTextExtractor(reader);

            StringBuilder text = new StringBuilder();

            for (
                    int page = 1;
                    page <= reader.getNumberOfPages();
                    page++
            ) {

                text.append(
                        extractor.getTextFromPage(page)
                );
            }

            return text.toString()
                    .replaceAll("\\s+", " ");
        }
    }
}