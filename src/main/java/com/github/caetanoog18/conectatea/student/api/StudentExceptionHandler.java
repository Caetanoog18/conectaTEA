package com.github.caetanoog18.conectatea.student.api;

import com.github.caetanoog18.conectatea.student.application.exception.EnrollmentNumberAlreadyInUseException;
import com.github.caetanoog18.conectatea.student.application.exception.InvalidStudentPortraitException;
import com.github.caetanoog18.conectatea.student.application.exception.StudentNotFoundException;
import com.github.caetanoog18.conectatea.student.application.exception.StudentPortraitTooLargeException;
import com.github.caetanoog18.conectatea.student.application.exception.StudentVersionConflictException;
import com.github.caetanoog18.conectatea.student.application.exception.StudentVersionRequiredException;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class StudentExceptionHandler {
    @ExceptionHandler(EnrollmentNumberAlreadyInUseException.class)
    public ResponseEntity<ProblemDetail> handleDuplicateEnrollment(
            EnrollmentNumberAlreadyInUseException exception) {
        return buildProblem(
                HttpStatus.CONFLICT,
                "Enrollment number already in use",
                exception.getMessage()
        );
    }

    @ExceptionHandler(StudentNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(StudentNotFoundException exception) {
        return buildProblem(
                HttpStatus.NOT_FOUND,
                "Student not found",
                exception.getMessage()
        );
    }

    @ExceptionHandler(InvalidStudentPortraitException.class)
    public ResponseEntity<ProblemDetail> handleInvalidPortrait(InvalidStudentPortraitException exception) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "Invalid student portrait",
                exception.getMessage()
        );
    }

    @ExceptionHandler(StudentPortraitTooLargeException.class)
    public ResponseEntity<ProblemDetail> handlePortraitTooLarge(StudentPortraitTooLargeException exception) {
        return buildProblem(
                HttpStatus.valueOf(413),
                "Student portrait too large",
                exception.getMessage()
        );
    }

    @ExceptionHandler(StudentVersionRequiredException.class)
    public ResponseEntity<ProblemDetail> handleMissingVersion(StudentVersionRequiredException exception) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "Student version required",
                exception.getMessage()
        );
    }

    @ExceptionHandler(StudentVersionConflictException.class)
    public ResponseEntity<ProblemDetail> handleVersionConflict(StudentVersionConflictException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());

        problem.setTitle("Student version conflict");
        problem.setProperty("code", "STUDENT_VERSION_CONFLICT");

        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    private ResponseEntity<ProblemDetail> buildProblem(
            HttpStatus status, String title, String detail
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);

        return ResponseEntity.status(status).body(problem);
    }
}