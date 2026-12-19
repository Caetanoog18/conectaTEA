package com.github.caetanoog18.conectatea.documentation;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=" +
                "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf="
})
@ActiveProfiles("docs")
@AutoConfigureMockMvc
class OpenApiContractCompletenessTest {

    private static final Set<String> HTTP_METHODS = Set.of(
            "get",
            "post",
            "put",
            "patch",
            "delete"
    );

    private static final Set<String> EXPECTED_PATHS = Set.of(
            "/api/statistics/age-groups.csv",
            "/api/session/login",
            "/api/session/current",
            "/api/session/refresh",
            "/api/session/logout",
            "/api/session/schools/{id}",

            "/api/auth/login",
            "/api/auth/me",

            "/api/users",
            "/api/users/{userId}",
            "/api/users/{userId}/status",

            "/api/me/institutions",
            "/api/me/institutions/{institutionId}/select",
            "/api/me/institutions/{institutionId}/members",
            "/api/institution",

            "/api/students",
            "/api/students/{studentId}",
            "/api/students/{studentId}/status",

            "/api/guardians",
            "/api/guardians/{guardianId}",
            "/api/guardians/{guardianId}/status",
            "/api/guardians/{guardianId}/students",

            "/api/students/{studentId}/guardians",
            "/api/students/{studentId}/guardians/{guardianId}",

            "/api/student-guardian-links/{linkId}/consents",
            "/api/student-guardian-links/{linkId}/consents/active",
            "/api/consents/{consentId}",
            "/api/consents/{consentId}/revoke",

            "/api/care-team/professionals",
            "/api/students/{studentId}/care-team",
            "/api/care-team-links/{linkId}",
            "/api/care-team-links/{linkId}/end",

            "/api/me/students/{studentId}",
            "/api/me/students/{studentId}/portrait",
            "/api/me/students/{studentId}/observations",
            "/api/me/students/{studentId}/observations/{observationId}",
            "/api/me/students/{studentId}/timeline",

            "/api/audit-events",

            "/api/me/students/{studentId}/reports",
            "/api/me/students/{studentId}/reports/pdf",

            "/api/me/students",
            "/api/me/students/{studentId}/legal-guardians",

            "/api/me/students/{studentId}/medical-documents",
            "/api/me/students/{studentId}/medical-documents/{documentId}/file",

            "/api/invitations",
            "/api/invitations/accept"
    );

    private static final Set<String> EXPECTED_OPERATION_IDS = Set.of(
            "exportAgeGroupStatistics",
            "browserLogin",
            "browserCurrent",
            "browserRefresh",
            "browserLogout",
            "browserSelect",

            "login",
            "getCurrentUser",

            "sendInvitation",
            "acceptInvitation",

            "listUsers",
            "getUser",
            "updateUserStatus",

            "listMyInstitutions",
            "selectInstitution",
            "addInstitutionMember",
            "createInstitution",
            "getInstitution",
            "updateInstitution",

            "createStudent",
            "listStudents",
            "getStudent",
            "updateStudent",
            "updateStudentStatus",

            "createGuardian",
            "listGuardians",
            "getGuardian",
            "updateGuardian",
            "updateGuardianStatus",

            "createStudentGuardianLink",
            "listStudentGuardians",
            "listGuardianStudents",
            "updateStudentGuardianLink",
            "deleteStudentGuardianLink",

            "createConsent",
            "getConsent",
            "getActiveConsent",
            "listConsentHistory",
            "revokeConsent",

            "listCareTeamProfessionals",
            "createProfessionalLink",
            "listStudentCareTeam",
            "getProfessionalLink",
            "endProfessionalLink",

            "getAccessibleStudentProfile",

            "getStudentPortrait",
            "saveStudentPortrait",
            "deleteStudentPortrait",

            "createObservation",
            "listAuthorizedObservations",
            "getAuthorizedObservation",

            "getAuthorizedStudentTimeline",
            "searchAuditEvents",

            "generateStudentReport",
            "exportStudentReportPdf",

            "listAccessibleStudents",
            "listAccessibleLegalGuardianContacts",

            "uploadMedicalDocument",
            "listMedicalDocuments",
            "downloadMedicalDocument"
    );

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldExposeExactlyTheExpectedApiPaths() throws Exception {
        String specification = specification();

        Map<String, Object> paths = JsonPath.read(
                specification,
                "$.paths"
        );

        assertThat(paths.keySet())
                .containsExactlyInAnyOrderElementsOf(EXPECTED_PATHS);
    }

    @Test
    void everyOperationShouldHaveUniqueIdTagAndResponses() throws Exception {
        String specification = specification();

        Map<String, Map<String, Object>> paths = JsonPath.read(
                specification,
                "$.paths"
        );

        Set<String> operationIds = new HashSet<>();

        paths.forEach((path, pathItem) ->
                pathItem.forEach((method, rawOperation) -> {
                    if (!HTTP_METHODS.contains(method)) {
                        return;
                    }

                    assertThat(rawOperation)
                            .as("%s %s must be an operation", method, path)
                            .isInstanceOf(Map.class);

                    Map<?, ?> operation = (Map<?, ?>) rawOperation;

                    assertThat(operation.get("operationId"))
                            .as("%s %s must have operationId", method, path)
                            .isInstanceOf(String.class);

                    String operationId = (String) operation.get("operationId");

                    assertThat(operationId)
                            .as("%s %s operationId", method, path)
                            .isNotBlank();

                    assertThat(operationIds.add(operationId))
                            .as("operationId %s must be unique", operationId)
                            .isTrue();

                    assertThat(operation.get("tags"))
                            .as("%s %s must have tags", method, path)
                            .isInstanceOf(List.class);

                    assertThat((List<?>) operation.get("tags"))
                            .as("%s %s tags", method, path)
                            .isNotEmpty();

                    assertThat(operation.get("responses"))
                            .as("%s %s must have responses", method, path)
                            .isInstanceOf(Map.class);

                    assertThat((Map<?, ?>) operation.get("responses"))
                            .as("%s %s responses", method, path)
                            .isNotEmpty();
                })
        );

        assertThat(operationIds)
                .containsExactlyInAnyOrderElementsOf(EXPECTED_OPERATION_IDS);
    }

    @Test
    void studentPortraitShouldExposeExpectedOperations() throws Exception {
        String specification = specification();

        String portraitPath =
                "$.paths['/api/me/students/{studentId}/portrait']";

        Map<String, Object> portrait = JsonPath.read(
                specification,
                portraitPath
        );

        assertThat(portrait.keySet())
                .filteredOn(HTTP_METHODS::contains)
                .containsExactlyInAnyOrder(
                        "get",
                        "put",
                        "delete"
                );

        String getOperationId = JsonPath.read(
                specification,
                portraitPath + ".get.operationId"
        );

        String putOperationId = JsonPath.read(
                specification,
                portraitPath + ".put.operationId"
        );

        String deleteOperationId = JsonPath.read(
                specification,
                portraitPath + ".delete.operationId"
        );

        assertThat(getOperationId)
                .isEqualTo("getStudentPortrait");

        assertThat(putOperationId)
                .isEqualTo("saveStudentPortrait");

        assertThat(deleteOperationId)
                .isEqualTo("deleteStudentPortrait");

        Map<String, Object> requestContent = JsonPath.read(
                specification,
                portraitPath + ".put.requestBody.content"
        );

        assertThat(requestContent)
                .containsKey("multipart/form-data");
    }

    @Test
    void bearerLoginShouldHaveNoSecurityRequirement() throws Exception {
        String specification = specification();

        List<?> globalSecurity = JsonPath.read(
                specification,
                "$.security"
        );

        List<?> loginSecurity = JsonPath.read(
                specification,
                "$.paths['/api/auth/login'].post.security"
        );

        assertThat(globalSecurity).isNotEmpty();
        assertThat(loginSecurity).isEmpty();
    }

    private String specification() throws Exception {
        return mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }
}