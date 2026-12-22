package com.github.caetanoog18.conectatea.student.application.exception;

public class StudentVersionConflictException extends RuntimeException {
    public StudentVersionConflictException() {
        super("The student was modified by another operation.");
    }
}