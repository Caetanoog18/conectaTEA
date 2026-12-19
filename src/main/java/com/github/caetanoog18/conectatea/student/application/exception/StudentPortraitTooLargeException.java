package com.github.caetanoog18.conectatea.student.application.exception;

public class StudentPortraitTooLargeException extends RuntimeException {
    public StudentPortraitTooLargeException() {
        super("Student portrait exceeds the maximum size of 2 MiB");
    }
}