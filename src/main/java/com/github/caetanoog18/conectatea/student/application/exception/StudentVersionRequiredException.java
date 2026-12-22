package com.github.caetanoog18.conectatea.student.application.exception;

public class StudentVersionRequiredException extends RuntimeException {
    public StudentVersionRequiredException() {
        super("The current student version is required.");
    }
}