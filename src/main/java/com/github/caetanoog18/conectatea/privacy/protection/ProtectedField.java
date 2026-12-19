package com.github.caetanoog18.conectatea.privacy.protection;

public enum ProtectedField {
    OBSERVATION_TITLE("observations.title"),
    OBSERVATION_CONTENT("observations.content"),

    MEDICAL_DOCUMENT_TITLE("medical_documents.title"),
    MEDICAL_DOCUMENT_CONTENT("medical_documents.content"),

    STUDENT_PORTRAIT("student_portraits.photo"),

    STUDENT_CPF("students.cpf"),
    STUDENT_FULL_NAME("students.full_name"),
    STUDENT_PREFERRED_NAME("students.preferred_name"),
    STUDENT_BIRTH_DATE("students.birth_date"),
    STUDENT_ENROLLMENT("students.enrollment_number"),

    GUARDIAN_CPF("guardians.cpf"),
    GUARDIAN_FULL_NAME("guardians.full_name"),
    GUARDIAN_EMAIL("guardians.email"),
    GUARDIAN_PHONE("guardians.phone"),

    USER_CPF("users.cpf"),
    USER_FULL_NAME("users.full_name"),
    USER_EMAIL("users.email");

    private final String identifier;

    ProtectedField(String identifier) {
        this.identifier = identifier;
    }

    public String identifier() {
        return identifier;
    }
}