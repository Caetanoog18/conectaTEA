package com.github.caetanoog18.conectatea.student.application;

import com.github.caetanoog18.conectatea.careteam.application.StudentAccessService;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.institution.application.CurrentInstitutionService;
import com.github.caetanoog18.conectatea.student.api.dto.StudentResponse;
import com.github.caetanoog18.conectatea.student.application.exception.InvalidStudentPortraitException;
import com.github.caetanoog18.conectatea.student.application.exception.StudentNotFoundException;
import com.github.caetanoog18.conectatea.student.domain.Student;
import com.github.caetanoog18.conectatea.student.infrastructure.StudentPortraitRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class StudentPortraitServiceTest {
    private static final String EMAIL = "professional@example.org";

    private CurrentInstitutionService institutions;
    private StudentAccessService studentAccess;
    private StudentService studentService;
    private StudentPortraitRepository portraitRepository;
    private StudentPortraitImageProcessor imageProcessor;

    private StudentPortraitService service;

    private UUID institutionId;
    private UUID studentId;

    private MockMultipartFile file;

    @BeforeEach
    void setUp() {
        institutions = mock(
                CurrentInstitutionService.class,
                RETURNS_DEEP_STUBS
        );

        studentAccess = mock(StudentAccessService.class);
        studentService = mock(StudentService.class);

        portraitRepository = mock(
                StudentPortraitRepository.class
        );

        imageProcessor = mock(
                StudentPortraitImageProcessor.class
        );

        service = new StudentPortraitService(
                institutions,
                studentAccess,
                studentService,
                portraitRepository,
                imageProcessor
        );

        institutionId = UUID.randomUUID();
        studentId = UUID.randomUUID();

        file = new MockMultipartFile(
                "file",
                "portrait.jpg",
                "image/jpeg",
                new byte[]{1, 2, 3}
        );

        when(institutions.getCurrent().institutionId())
                .thenReturn(institutionId);
    }

    @Test
    void administratorShouldReadPortrait() {
        configureRole(UserRole.ADMINISTRATOR);

        StudentResponse student = mock(StudentResponse.class);

        when(student.birthDate())
                .thenReturn(LocalDate.of(2021, 6, 1));

        when(studentService.findById(studentId))
                .thenReturn(student);

        byte[] photo = {1, 2, 3};

        when(portraitRepository.findByInstitutionIdAndStudentId(
                institutionId,
                studentId
        )).thenReturn(Optional.of(photo));

        var response = service.findByStudentId(
                studentId,
                EMAIL
        );

        assertThat(response.editable()).isTrue();

        assertThat(response.image())
                .isEqualTo(
                        Base64.getEncoder().encodeToString(photo)
                );

        assertThat(response.age()).isNotBlank();

        verifyNoInteractions(studentAccess);
    }

    @Test
    void coordinatorShouldSavePortrait() {
        configureRole(UserRole.PEDAGOGICAL_COORDINATOR);

        byte[] normalized = {4, 5, 6};

        when(imageProcessor.normalize(file))
                .thenReturn(normalized);

        when(portraitRepository.save(
                institutionId,
                studentId,
                normalized
        )).thenReturn(true);

        service.save(studentId, file);

        verify(studentService).findById(studentId);

        verify(imageProcessor).normalize(file);

        verify(portraitRepository).save(
                institutionId,
                studentId,
                normalized
        );
    }

    @Test
    void teacherShouldReadAuthorizedPortrait() {
        configureRole(UserRole.TEACHER);

        Student student = mock(Student.class);

        when(student.getBirthDate())
                .thenReturn(LocalDate.of(2021, 6, 1));

        when(studentAccess.requireProfileReadAccess(
                studentId,
                EMAIL
        )).thenReturn(student);

        when(portraitRepository.findByInstitutionIdAndStudentId(
                institutionId,
                studentId
        )).thenReturn(Optional.empty());

        var response = service.findByStudentId(
                studentId,
                EMAIL
        );

        assertThat(response.editable()).isFalse();
        assertThat(response.image()).isNull();
        assertThat(response.age()).isNotBlank();

        verify(studentAccess).requireProfileReadAccess(
                studentId,
                EMAIL
        );

        verifyNoInteractions(studentService);
    }

    @Test
    void shouldRejectProfessionalWithoutAccess() {
        configureRole(UserRole.PSYCHOLOGIST);

        when(studentAccess.requireProfileReadAccess(
                studentId,
                EMAIL
        )).thenThrow(
                new AccessDeniedException("Access denied")
        );

        assertThrows(
                AccessDeniedException.class,
                () -> service.findByStudentId(
                        studentId,
                        EMAIL
                )
        );

        verifyNoInteractions(portraitRepository);
    }

    @Test
    void teacherShouldNotSavePortrait() {
        configureRole(UserRole.TEACHER);

        assertThrows(
                AccessDeniedException.class,
                () -> service.save(studentId, file)
        );

        verifyNoInteractions(
                studentService,
                imageProcessor,
                portraitRepository
        );
    }

    @Test
    void physicianShouldNotDeletePortrait() {
        configureRole(UserRole.PHYSICIAN);

        assertThrows(AccessDeniedException.class, () -> service.delete(studentId));

        verifyNoInteractions(studentService, portraitRepository);
    }

    @Test
    void shouldRejectMissingStudentBeforeProcessingImage() {
        configureRole(UserRole.ADMINISTRATOR);

        when(studentService.findById(studentId)).thenThrow(new StudentNotFoundException(studentId));

        assertThrows(StudentNotFoundException.class, () -> service.save(studentId, file));

        verifyNoInteractions(
                imageProcessor,
                portraitRepository
        );
    }

    @Test
    void shouldNotPersistInvalidImage() {
        configureRole(UserRole.ADMINISTRATOR);

        when(imageProcessor.normalize(file))
                .thenThrow(
                        new InvalidStudentPortraitException(
                                "Invalid image"
                        )
                );

        assertThrows(
                InvalidStudentPortraitException.class,
                () -> service.save(studentId, file)
        );

        verifyNoInteractions(portraitRepository);
    }

    @Test
    void shouldRejectStudentRemovedDuringProcessing() {
        configureRole(UserRole.ADMINISTRATOR);

        byte[] normalized = {4, 5, 6};

        when(imageProcessor.normalize(file))
                .thenReturn(normalized);

        when(portraitRepository.save(
                institutionId,
                studentId,
                normalized
        )).thenReturn(false);

        assertThrows(StudentNotFoundException.class, () -> service.save(studentId, file));
    }

    @Test
    void administratorShouldDeletePortrait() {
        configureRole(UserRole.ADMINISTRATOR);

        when(portraitRepository.deleteByInstitutionIdAndStudentId(
                institutionId,
                studentId
        )).thenReturn(true);

        service.delete(studentId);

        verify(studentService).findById(studentId);

        verify(portraitRepository)
                .deleteByInstitutionIdAndStudentId(institutionId, studentId);
    }

    @Test
    void deletingMissingPortraitShouldBeIdempotent() {
        configureRole(UserRole.ADMINISTRATOR);

        when(portraitRepository.deleteByInstitutionIdAndStudentId(
                institutionId,
                studentId
        )).thenReturn(false);

        service.delete(studentId);

        verify(portraitRepository)
                .deleteByInstitutionIdAndStudentId(institutionId, studentId);
    }

    private void configureRole(UserRole role) {
        when(institutions.getCurrent().role()).thenReturn(role);
    }
}