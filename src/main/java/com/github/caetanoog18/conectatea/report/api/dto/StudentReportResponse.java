package com.github.caetanoog18.conectatea.report.api.dto;

import com.github.caetanoog18.conectatea.consent.domain.ConsentPurpose;
import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.observation.api.dto.ObservationResponse;
import com.github.caetanoog18.conectatea.student.api.StudentAge;
import com.github.caetanoog18.conectatea.student.domain.Student;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record StudentReportResponse(
        UUID reportId,
        Instant generatedAt,
        StudentSummary student,
        RequesterSummary generatedBy,
        ConsentPurpose purpose,
        Instant from,
        Instant to,
        int totalObservations,
        List<ObservationResponse> observations,
        GenerateStudentReportRequest.AuthorProfile authorProfile

) {

    public StudentReportResponse(
            UUID reportId,
            Instant generatedAt,
            StudentSummary student,
            RequesterSummary generatedBy,
            ConsentPurpose purpose,
            Instant from,
            Instant to,
            int totalObservations,
            List<ObservationResponse> observations
    ) {
        this(
                reportId,
                generatedAt,
                student,
                generatedBy,
                purpose,
                from,
                to,
                totalObservations,
                observations,
                null
        );
    }

    public StudentReportResponse {
        observations = List.copyOf(observations);
    }

    public record StudentSummary(
            UUID id,
            String fullName,
            String preferredName,
            String enrollmentNumber,
            int schoolYear,
            String gradeLevel,
            String className,
            String age,
            String school

    ) {

        public StudentSummary(
                UUID id,
                String fullName,
                String preferredName,
                String enrollmentNumber,
                int schoolYear,
                String gradeLevel,
                String className
        ) {
            this(
                    id,
                    fullName,
                    preferredName,
                    enrollmentNumber,
                    schoolYear,
                    gradeLevel,
                    className,
                    "Não informada",
                    "Instituição"
            );
        }

        public static StudentSummary from(
                Student student
        ) {
            return from(
                    student,
                    Instant.now(),
                    "Instituição"
            );
        }

        public static StudentSummary from(
                Student student,
                Instant issuedAt,
                String school
        ) {
            return new StudentSummary(
                    student.getId(),
                    student.getFullName(),
                    student.getPreferredName(),
                    student.getEnrollmentNumber(),
                    student.getSchoolYear(),
                    student.getGradeLevel(),
                    student.getClassName(),
                    StudentAge.at(
                            student.getBirthDate(),
                            issuedAt
                    ),
                    school
            );
        }
    }

    public record RequesterSummary(
            UUID id,
            String fullName

    ) {

        public static RequesterSummary from(User user) {
            return new RequesterSummary(user.getId(), user.getFullName());
        }
    }
}