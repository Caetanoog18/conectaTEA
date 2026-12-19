package com.github.caetanoog18.conectatea.student.application.exception;

public class InvalidStudentPortraitException extends RuntimeException {
    public InvalidStudentPortraitException(String message) {
        super(message);
    }

    public InvalidStudentPortraitException(String message, Throwable cause) {
        super(message, cause);
    }
}