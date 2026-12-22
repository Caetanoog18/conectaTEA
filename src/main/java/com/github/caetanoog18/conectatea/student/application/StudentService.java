package com.github.caetanoog18.conectatea.student.application;

import com.github.caetanoog18.conectatea.institution.application.RegistrationAccess;
import com.github.caetanoog18.conectatea.student.application.exception.StudentVersionConflictException;
import com.github.caetanoog18.conectatea.student.application.exception.StudentVersionRequiredException;
import com.github.caetanoog18.conectatea.audit.application.AuditedOperation;
import com.github.caetanoog18.conectatea.audit.domain.AuditAction;
import com.github.caetanoog18.conectatea.shared.api.dto.PagedResponse;
import com.github.caetanoog18.conectatea.student.api.dto.StudentRequest;
import com.github.caetanoog18.conectatea.student.api.dto.StudentResponse;
import com.github.caetanoog18.conectatea.student.api.dto.UpdateStudentStatusRequest;
import com.github.caetanoog18.conectatea.student.application.exception.EnrollmentNumberAlreadyInUseException;
import com.github.caetanoog18.conectatea.student.application.exception.StudentNotFoundException;
import com.github.caetanoog18.conectatea.student.domain.Student;
import com.github.caetanoog18.conectatea.student.infrastructure.StudentRepository;
import com.github.caetanoog18.conectatea.shared.domain.Cpf;
import com.github.caetanoog18.conectatea.shared.domain.CpfAlreadyInUseException;
import com.github.caetanoog18.conectatea.shared.domain.RegistrationConflictException;
import com.github.caetanoog18.conectatea.student.infrastructure.cache.StudentCountService;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.UUID;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class StudentService {
    private final RegistrationAccess access;
    private final StudentRepository studentRepository;
    private final AuditedOperation auditedOperation;
    private final StudentCountService studentCountService;

    public StudentService(
            RegistrationAccess access,
            StudentRepository studentRepository,
            AuditedOperation auditedOperation,
            StudentCountService studentCountService
    ) {
        this.access = access;
        this.studentRepository = studentRepository;
        this.auditedOperation = auditedOperation;
        this.studentCountService = studentCountService;
    }

    @Transactional
    public StudentResponse create(StudentRequest request, String authenticatedEmail) {
        return auditedOperation.execute(
                AuditAction.STUDENT_CREATE,
                null,
                null,
                authenticatedEmail,
                () -> createStudent(request),
                StudentResponse::id
        );
    }

    private StudentResponse createStudent(StudentRequest request) {
        if (studentRepository.existsByInstitutionIdAndEnrollmentNumberIgnoreCase(access.institutionId(), request.enrollmentNumber())) {
            throw new EnrollmentNumberAlreadyInUseException();
        }

        String cpf = Cpf.normalize(request.cpf());

        if (studentRepository.existsByInstitutionIdAndCpf(access.institutionId(), cpf)) {
            throw new CpfAlreadyInUseException();
        }

        Student student = new Student(
                request.fullName(),
                request.preferredName(),
                request.birthDate(),
                request.enrollmentNumber(),
                request.schoolYear(),
                request.gradeLevel(),
                request.className(),
                cpf
        );

        student.assignInstitution(access.institutionId());

        return StudentResponse.from(save(student));
    }

    public PagedResponse<StudentResponse> findAll(int page, int size) {
        UUID institutionId = access.institutionId();

        PageRequest pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Order.asc("id"))
        );

        List<StudentResponse> content = studentRepository
                .findStudentsByInstitutionId(institutionId, pageable)
                .stream()
                .map(StudentResponse::from)
                .toList();

        Page<StudentResponse> students = PageableExecutionUtils.getPage(
                content,
                pageable,
                () -> studentCountService.count(institutionId)
        );

        return PagedResponse.from(students);
    }

    public StudentResponse findById(UUID studentId) {
        return StudentResponse.from(findStudent(studentId));
    }

    @Transactional
    public StudentResponse update(UUID studentId, StudentRequest request, String authenticatedEmail) {
        return auditedOperation.execute(
                AuditAction.STUDENT_UPDATE,
                studentId,
                studentId,
                authenticatedEmail,
                () -> updateStudent(studentId, request), StudentResponse::id);
    }

    private StudentResponse updateStudent(UUID studentId, StudentRequest request) {
        Student student = findStudent(studentId);
        validateVersion(student, request.version());

        if (studentRepository.existsByInstitutionIdAndEnrollmentNumberIgnoreCaseAndIdNot(access.institutionId(), request.enrollmentNumber(), studentId)) {
            throw new EnrollmentNumberAlreadyInUseException();
        }

        String cpf = Cpf.normalize(request.cpf());

        if (studentRepository.existsByInstitutionIdAndCpfAndIdNot(access.institutionId(), cpf, studentId)) {
            throw new CpfAlreadyInUseException();
        }

        student.update(
                request.fullName(),
                request.preferredName(),
                request.birthDate(),
                request.enrollmentNumber(),
                request.schoolYear(),
                request.gradeLevel(),
                request.className(),
                cpf
        );

        return StudentResponse.from(save(student));
    }

    private void validateVersion(Student student, Long version) {
        if (version == null) {
            throw new StudentVersionRequiredException();
        }

        if (student.getVersion() != version.longValue()) {
            throw new StudentVersionConflictException();
        }
    }

    @Transactional
    public StudentResponse updateStatus(
            UUID studentId,
            UpdateStudentStatusRequest request,
            String authenticatedEmail
    ) {
        return auditedOperation.execute(
                AuditAction.STUDENT_STATUS_UPDATE,
                studentId,
                studentId,
                authenticatedEmail,
                () -> updateStudentStatus(studentId, request), StudentResponse::id);
    }

    private StudentResponse updateStudentStatus(UUID studentId, UpdateStudentStatusRequest request) {
        Student student = findStudent(studentId);

        if (request.active()) {
            student.activate();
        } else {
            student.deactivate();
        }

        return StudentResponse.from(save(student));
    }

    private Student findStudent(UUID studentId) {
        return studentRepository
                .findByIdAndInstitutionId(studentId, access.institutionId())
                .orElseThrow(() -> new StudentNotFoundException(studentId));
    }

    private Student save(Student student) {
        try {
            return studentRepository.saveAndFlush(student);
        } catch (OptimisticLockingFailureException exception) {
            throw new StudentVersionConflictException();
        } catch (DataIntegrityViolationException exception) {
            throw new RegistrationConflictException();
        }
    }
}