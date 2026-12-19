package com.github.caetanoog18.conectatea.privacy.api;

import com.github.caetanoog18.conectatea.privacy.crypto.DataProtectionException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.UUID;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DataProtectionExceptionHandler {
    private static final Logger log =
            LoggerFactory.getLogger(DataProtectionExceptionHandler.class);

    @ExceptionHandler(DataProtectionException.class)
    public ResponseEntity<ProblemDetail> handle(
            DataProtectionException exception
    ) {

        UUID incidentId = UUID.randomUUID();

        log.error(
                "Protected data operation failed. Incident={}",
                incidentId
        );

        ProblemDetail problem = ProblemDetail.forStatus(
                HttpStatus.INTERNAL_SERVER_ERROR
        );

        problem.setTitle(
                "Falha no processamento dos dados"
        );

        problem.setDetail(
                "Não foi possível concluir a operação."
        );

        problem.setProperty(
                "incidentId",
                incidentId.toString()
        );

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .header("Cache-Control", "no-store")
                .body(problem);
    }
}