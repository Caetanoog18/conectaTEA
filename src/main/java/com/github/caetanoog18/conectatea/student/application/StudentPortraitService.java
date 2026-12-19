package com.github.caetanoog18.conectatea.student.application;

import com.github.caetanoog18.conectatea.careteam.application.StudentAccessService;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.institution.application.CurrentInstitutionService;
import com.github.caetanoog18.conectatea.student.api.StudentAge;
import com.github.caetanoog18.conectatea.student.api.dto.StudentPortraitResponse;
import com.github.caetanoog18.conectatea.student.application.exception.StudentNotFoundException;
import com.github.caetanoog18.conectatea.student.infrastructure.StudentPortraitRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.UUID;

@Service
public class StudentPortraitService {
    private final CurrentInstitutionService institutions;
    private final StudentAccessService studentAccess;
    private final StudentService studentService;
    private final StudentPortraitRepository portraitRepository;
    private final StudentPortraitImageProcessor imageProcessor;

    public StudentPortraitService(
            CurrentInstitutionService institutions,
            StudentAccessService studentAccess,
            StudentService studentService,
            StudentPortraitRepository portraitRepository,
            StudentPortraitImageProcessor imageProcessor
    ) {
        this.institutions = institutions;
        this.studentAccess = studentAccess;
        this.studentService = studentService;
        this.portraitRepository = portraitRepository;
        this.imageProcessor = imageProcessor;
    }

    @Transactional(readOnly = true)
    public StudentPortraitResponse findByStudentId(UUID studentId, String authenticatedEmail) {
        var context = institutions.getCurrent();

        boolean editable = canManagePortrait(context.role());

        LocalDate birthDate;

        if (editable) {
            birthDate = studentService
                    .findById(studentId)
                    .birthDate();
        } else {
            birthDate = studentAccess
                    .requireProfileReadAccess(
                            studentId,
                            authenticatedEmail
                    )
                    .getBirthDate();
        }

        String image = portraitRepository
                .findByInstitutionIdAndStudentId(
                        context.institutionId(),
                        studentId
                )
                .map(Base64.getEncoder()::encodeToString)
                .orElse(null);

        String age = StudentAge.at(
                birthDate,
                Instant.now()
        );

        return new StudentPortraitResponse(
                image,
                age,
                editable
        );
    }

    public void save(
            UUID studentId,
            MultipartFile file
    ) {
        UUID institutionId = requireManagementAccess();

        studentService.findById(studentId);

        byte[] normalizedImage = imageProcessor.normalize(file);

        boolean saved = portraitRepository.save(
                institutionId,
                studentId,
                normalizedImage
        );

        if (!saved) {
            throw new StudentNotFoundException(studentId);
        }
    }

    public void delete(UUID studentId) {
        UUID institutionId = requireManagementAccess();

        studentService.findById(studentId);

        portraitRepository.deleteByInstitutionIdAndStudentId(institutionId, studentId);
    }

    private UUID requireManagementAccess() {
        var context = institutions.getCurrent();

        if (!canManagePortrait(context.role())) {
            throw new AccessDeniedException("Student portrait management is not allowed");
        }

        return context.institutionId();
    }

    private boolean canManagePortrait(UserRole role) {
        return role == UserRole.ADMINISTRATOR || role == UserRole.PEDAGOGICAL_COORDINATOR;
    }
}