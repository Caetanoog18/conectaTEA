package com.github.caetanoog18.conectatea.student.api;

import com.github.caetanoog18.conectatea.student.api.dto.StudentPortraitResponse;
import com.github.caetanoog18.conectatea.student.application.StudentPortraitService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StudentPortraitTest {
    private StudentPortraitService portraitService;
    private StudentPortraitController controller;

    private UUID studentId;
    private Jwt jwt;

    @BeforeEach
    void setUp() {
        portraitService = mock(StudentPortraitService.class);

        controller = new StudentPortraitController(
                portraitService
        );

        studentId = UUID.randomUUID();

        jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("professional@example.org")
                .build();
    }

    @Test
    void shouldReturnStudentPortrait() {
        StudentPortraitResponse portrait =
                new StudentPortraitResponse(
                        "aW1hZ2U=",
                        "5 anos, 6 meses e 17 dias",
                        true
                );

        when(portraitService.findByStudentId(
                studentId,
                jwt.getSubject()
        )).thenReturn(portrait);

        var response = controller.read(studentId, jwt);

        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(response.getBody())
                .isEqualTo(portrait);

        verify(portraitService).findByStudentId(
                studentId,
                jwt.getSubject()
        );
    }

    @Test
    void shouldPreventPortraitCaching() {
        StudentPortraitResponse portrait =
                new StudentPortraitResponse(
                        null,
                        "5 anos, 6 meses e 17 dias",
                        false
                );

        when(portraitService.findByStudentId(
                studentId,
                jwt.getSubject()
        )).thenReturn(portrait);

        var response = controller.read(studentId, jwt);

        assertThat(response.getHeaders().getCacheControl())
                .contains("no-store");
    }

    @Test
    void shouldReturnAgeWhenPortraitIsMissing() {
        StudentPortraitResponse portrait =
                new StudentPortraitResponse(
                        null,
                        "8 anos, 5 meses e 1 dia",
                        false
                );

        when(portraitService.findByStudentId(
                studentId,
                jwt.getSubject()
        )).thenReturn(portrait);

        var response = controller.read(studentId, jwt);

        StudentPortraitResponse body = response.getBody();

        assertThat(body).isNotNull();

        assertThat(body.image()).isNull();

        assertThat(body.age())
                .isEqualTo("8 anos, 5 meses e 1 dia");

        assertThat(body.editable()).isFalse();
    }

    @Test
    void shouldSaveStudentPortrait() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "portrait.jpg",
                "image/jpeg",
                new byte[]{1, 2, 3}
        );

        var response = controller.save(
                studentId,
                file
        );

        assertThat(response.getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(response.getBody()).isNull();

        verify(portraitService).save(
                studentId,
                file
        );
    }

    @Test
    void shouldDeleteStudentPortrait() {
        var response = controller.delete(studentId);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(response.getBody()).isNull();

        verify(portraitService).delete(studentId);
    }
}