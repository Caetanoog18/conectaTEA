package com.github.caetanoog18.conectatea.identity.invitation;

import org.springframework.http.CacheControl;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = InvitationController.class)
public class InvitationExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handleStatus(ResponseStatusException exception) {
        String detail = resolveDetail(exception);

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(exception.getStatusCode(), detail);

        return ResponseEntity
                .status(exception.getStatusCode())
                .cacheControl(CacheControl.noStore())
                .body(problem);
    }

    private String resolveDetail(ResponseStatusException exception) {
        return switch (exception.getStatusCode().value()) {
            case 400 -> "Invalid registration data";
            case 409 -> "Registration conflict";
            case 410 -> "Invitation is invalid or expired";
            case 503 -> "Invitation delivery unavailable";
            default -> "Unable to process invitation";
        };
    }
}