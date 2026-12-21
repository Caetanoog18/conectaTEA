package com.github.caetanoog18.conectatea.report.application;

import com.github.caetanoog18.conectatea.audit.application.AuditedOperation;
import com.github.caetanoog18.conectatea.audit.domain.AuditAction;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.institution.application.CurrentInstitutionService;
import com.github.caetanoog18.conectatea.institution.domain.Institution;
import com.github.caetanoog18.conectatea.institution.infrastructure.InstitutionRepository;
import com.github.caetanoog18.conectatea.observation.api.dto.ObservationResponse;
import com.github.caetanoog18.conectatea.observation.infrastructure.ObservationRepository;
import com.github.caetanoog18.conectatea.report.api.dto.GenerateStudentReportRequest;
import com.github.caetanoog18.conectatea.report.api.dto.GenerateStudentReportRequest.AuthorProfile;
import com.github.caetanoog18.conectatea.report.api.dto.StudentReportResponse;
import com.github.caetanoog18.conectatea.report.infrastructure.StudentReportPdfRenderer;
import com.github.caetanoog18.conectatea.timeline.infrastructure.ObservationTimelineSpecification;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class StudentReportService {
    private static final int MAX_OBSERVATIONS = 500;
    private static final Duration MAX_PERIOD = Duration.ofDays(366);
    private final CurrentInstitutionService institutions;
    private final InstitutionRepository institutionRepository;
    private final ReportAccessService reportAccessService;
    private final ObservationRepository observationRepository;
    private final AuditedOperation auditedOperation;
    private final StudentReportPdfRenderer pdfRenderer;

    public StudentReportService(
            CurrentInstitutionService institutions,
            InstitutionRepository institutionRepository,
            ReportAccessService reportAccessService,
            ObservationRepository observationRepository,
            AuditedOperation auditedOperation,
            StudentReportPdfRenderer pdfRenderer
    ) {
        this.institutions = institutions;
        this.institutionRepository = institutionRepository;
        this.reportAccessService = reportAccessService;
        this.observationRepository = observationRepository;
        this.auditedOperation = auditedOperation;
        this.pdfRenderer = pdfRenderer;
    }

    public StudentReportResponse generate(
            UUID studentId,
            GenerateStudentReportRequest request,
            String authenticatedEmail
    ) {
        return auditedOperation.execute(
                AuditAction.REPORT_GENERATE,
                studentId,
                null,
                authenticatedEmail,
                () -> buildReport(
                        studentId,
                        request,
                        authenticatedEmail
                ),
                StudentReportResponse::reportId
        );
    }

    public GeneratedReportPdf generatePdf(
            UUID studentId,
            GenerateStudentReportRequest request,
            String authenticatedEmail
    ) {
        return auditedOperation.execute(
                AuditAction.REPORT_PDF_EXPORT,
                studentId,
                null,
                authenticatedEmail,
                () -> {

                    StudentReportResponse report = buildReport(
                            studentId,
                            request,
                            authenticatedEmail
                    );

                    byte[] content = pdfRenderer.render(report);

                    return new GeneratedReportPdf(
                            report.reportId(),
                            content
                    );
                },
                GeneratedReportPdf::reportId
        );
    }

    private StudentReportResponse buildReport(
            UUID studentId,
            GenerateStudentReportRequest request,
            String authenticatedEmail
    ) {

        var access = reportAccessService.requireGenerationAccess(
                studentId,
                authenticatedEmail
        );

        validatePeriod(request);

        UUID institutionId = institutions
                .getCurrent()
                .institutionId();

        if (!institutionId.equals(
                access.student().getInstitutionId()
        )) {
            throw new AccessDeniedException(
                    "Student institution access denied"
            );
        }

        var visible =
                ObservationTimelineSpecification.authorizedPeriod(
                        studentId,
                        institutionId,
                        access.requester(),
                        access.cross(),
                        access.purpose(),
                        request.from(),
                        request.to()
                );

        AuthorProfile profile = request.authorProfile();

        if (profile != null) {

            visible = visible.and(
                    (root, query, builder) -> {

                        var authorRole = root
                                .get("author")
                                .<UserRole>get("role");

                        return switch (profile) {

                            case ALL_TEACHERS ->
                                    authorRole.in(
                                            UserRole.TEACHER,
                                            UserRole.AEE_TEACHER
                                    );

                            case TEACHER ->
                                    builder.equal(
                                            authorRole,
                                            UserRole.TEACHER
                                    );

                            case AEE_TEACHER ->
                                    builder.equal(
                                            authorRole,
                                            UserRole.AEE_TEACHER
                                    );

                            case PSYCHOLOGIST ->
                                    builder.equal(
                                            authorRole,
                                            UserRole.PSYCHOLOGIST
                                    );

                            case PEDAGOGICAL_COORDINATOR ->
                                    builder.equal(
                                            authorRole,
                                            UserRole.PEDAGOGICAL_COORDINATOR
                                    );

                            case PHYSICIAN ->
                                    builder.equal(
                                            authorRole,
                                            UserRole.PHYSICIAN
                                    );
                        };
                    }
            );
        }

        var observations = observationRepository.findAll(
                visible,
                PageRequest.of(
                        0,
                        MAX_OBSERVATIONS + 1,
                        Sort.by(
                                Sort.Order.asc("occurredAt"),
                                Sort.Order.asc("id")
                        )
                )
        ).getContent();

        if (observations.size() > MAX_OBSERVATIONS) {
            throw new ResponseStatusException(
                    HttpStatus.valueOf(422),
                    "Report exceeds 500 observations; select a shorter period"
            );
        }

        var items = observations.stream()
                .map(ObservationResponse::from)
                .toList();

        String schoolName = institutionRepository
                .findById(institutionId)
                .map(Institution::getName)
                .orElseThrow(() ->
                        new AccessDeniedException(
                                "Institution access denied"
                        )
                );

        Instant issuedAt = Instant.now();

        return new StudentReportResponse(
                UUID.randomUUID(),
                issuedAt,
                StudentReportResponse.StudentSummary.from(
                        access.student(),
                        issuedAt,
                        schoolName
                ),
                StudentReportResponse.RequesterSummary.from(
                        access.requester()
                ),
                access.purpose(),
                request.from(),
                request.to(),
                items.size(),
                items,
                profile
        );
    }

    private static void validatePeriod(GenerateStudentReportRequest request) {

        if (request == null
                || request.from() == null
                || request.to() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Start and end dates are required"
            );
        }

        if (!request.from().isBefore(request.to())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Start date must be before end date"
            );
        }

        Duration period = Duration.between(
                request.from(),
                request.to()
        );

        if (period.compareTo(MAX_PERIOD) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Report period cannot exceed 366 days"
            );
        }
    }
}