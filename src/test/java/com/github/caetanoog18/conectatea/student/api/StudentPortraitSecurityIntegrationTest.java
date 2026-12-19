package com.github.caetanoog18.conectatea.student.api;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.student.api.dto.StudentPortraitResponse;
import com.github.caetanoog18.conectatea.student.application.StudentPortraitService;
import com.github.caetanoog18.conectatea.student.application.exception.InvalidStudentPortraitException;
import com.github.caetanoog18.conectatea.student.application.exception.StudentPortraitTooLargeException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=" +
                "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf="
})
@AutoConfigureMockMvc
class StudentPortraitSecurityIntegrationTest {
    private static final String ENDPOINT = "/api/me/students/{studentId}/portrait";
    private static final String EMAIL = "portrait-test@example.org";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StudentPortraitService portraitService;

    private final UUID studentId = UUID.randomUUID();

    @Test
    void anonymousUserShouldNotReadPortrait() throws Exception {
        mockMvc.perform(
                        get(ENDPOINT, studentId)
                )
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(portraitService);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "ADMINISTRATOR",
            "PEDAGOGICAL_COORDINATOR",
            "TEACHER",
            "AEE_TEACHER",
            "PSYCHOLOGIST",
            "PHYSICIAN"
    })
    void authorizedRolesShouldReadPortrait(
            String role
    ) throws Exception {
        boolean editable = role.equals("ADMINISTRATOR")
                || role.equals("PEDAGOGICAL_COORDINATOR");

        StudentPortraitResponse response =
                new StudentPortraitResponse(
                        "aW1hZ2U=",
                        "5 anos, 6 meses e 17 dias",
                        editable
                );

        when(portraitService.findByStudentId(
                studentId,
                EMAIL
        )).thenReturn(response);

        mockMvc.perform(
                        get(ENDPOINT, studentId)
                                .with(withRole(role))
                )
                .andExpect(status().isOk())
                .andExpect(
                        header().string(
                                "Cache-Control",
                                containsString("no-store")
                        )
                )
                .andExpect(
                        jsonPath("$.image").value("aW1hZ2U=")
                )
                .andExpect(
                        jsonPath("$.age")
                                .value("5 anos, 6 meses e 17 dias")
                )
                .andExpect(
                        jsonPath("$.editable").value(editable)
                );

        verify(portraitService).findByStudentId(
                studentId,
                EMAIL
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "ADMINISTRATOR",
            "PEDAGOGICAL_COORDINATOR"
    })
    void managementRolesShouldSavePortrait(
            String role
    ) throws Exception {
        mockMvc.perform(
                        multipart(
                                HttpMethod.PUT,
                                ENDPOINT,
                                studentId
                        )
                                .file(createFile())
                                .with(withRole(role))
                                .with(csrf())
                )
                .andExpect(status().isNoContent());

        verify(portraitService).save(
                eq(studentId),
                any(MultipartFile.class)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "ADMINISTRATOR",
            "PEDAGOGICAL_COORDINATOR"
    })
    void managementRolesShouldDeletePortrait(
            String role
    ) throws Exception {
        mockMvc.perform(
                        delete(ENDPOINT, studentId)
                                .with(withRole(role))
                                .with(csrf())
                )
                .andExpect(status().isNoContent());

        verify(portraitService).delete(studentId);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "TEACHER",
            "AEE_TEACHER",
            "PSYCHOLOGIST",
            "PHYSICIAN"
    })
    void professionalShouldNotSavePortrait(
            String role
    ) throws Exception {
        mockMvc.perform(
                        multipart(
                                HttpMethod.PUT,
                                ENDPOINT,
                                studentId
                        )
                                .file(createFile())
                                .with(withRole(role))
                                .with(csrf())
                )
                .andExpect(status().isForbidden());

        verifyNoInteractions(portraitService);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "TEACHER",
            "AEE_TEACHER",
            "PSYCHOLOGIST",
            "PHYSICIAN"
    })
    void professionalShouldNotDeletePortrait(
            String role
    ) throws Exception {
        mockMvc.perform(
                        delete(ENDPOINT, studentId)
                                .with(withRole(role))
                                .with(csrf())
                )
                .andExpect(status().isForbidden());

        verifyNoInteractions(portraitService);
    }

    @Test
    void unauthorizedRoleShouldNotReadPortrait()
            throws Exception {
        mockMvc.perform(
                        get(ENDPOINT, studentId)
                                .with(withRole("GUARDIAN"))
                )
                .andExpect(status().isForbidden());

        verifyNoInteractions(portraitService);
    }

    @Test
    void shouldReturnBadRequestForInvalidImage()
            throws Exception {
        doThrow(
                new InvalidStudentPortraitException(
                        "Invalid image"
                )
        ).when(portraitService).save(
                eq(studentId),
                any(MultipartFile.class)
        );

        mockMvc.perform(
                        multipart(
                                HttpMethod.PUT,
                                ENDPOINT,
                                studentId
                        )
                                .file(createFile())
                                .with(withRole("ADMINISTRATOR"))
                                .with(csrf())
                )
                .andExpect(status().isBadRequest())
                .andExpect(
                        jsonPath("$.title")
                                .value("Invalid student portrait")
                );
    }

    @Test
    void shouldReturnPayloadTooLargeForOversizedImage()
            throws Exception {
        doThrow(
                new StudentPortraitTooLargeException()
        ).when(portraitService).save(
                eq(studentId),
                any(MultipartFile.class)
        );

        mockMvc.perform(
                        multipart(
                                HttpMethod.PUT,
                                ENDPOINT,
                                studentId
                        )
                                .file(createFile())
                                .with(withRole("ADMINISTRATOR"))
                                .with(csrf())
                )
                .andExpect(status().is(413))
                .andExpect(
                        jsonPath("$.title")
                                .value("Student portrait too large")
                );
    }

    private MockMultipartFile createFile() {
        return new MockMultipartFile(
                "file",
                "portrait.jpg",
                "image/jpeg",
                new byte[]{1, 2, 3}
        );
    }

    private RequestPostProcessor withRole(String role) {
        return jwt()
                .jwt(token -> token.subject(EMAIL))
                .authorities(
                        new SimpleGrantedAuthority(
                                "ROLE_" + role
                        )
                );
    }
}