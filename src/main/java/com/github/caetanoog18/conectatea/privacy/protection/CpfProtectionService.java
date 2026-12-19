package com.github.caetanoog18.conectatea.privacy.protection;

import com.github.caetanoog18.conectatea.shared.domain.Cpf;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.util.Objects;
import java.util.UUID;

@Service
@ConditionalOnProperty(
        prefix = "app.privacy",
        name = "enabled",
        havingValue = "true"
)
public class CpfProtectionService {
    private final FieldProtectionService protection;

    public CpfProtectionService(FieldProtectionService protection) {
        this.protection = protection;
    }

    public byte[] encrypt(
            UUID institutionId,
            UUID recordId,
            ProtectedField field,
            String cpf
    ) {
        validateField(field);

        return protection.protectText(
                institutionId,
                recordId,
                field,
                Cpf.normalize(cpf)
        );
    }

    public String decrypt(
            UUID institutionId,
            UUID recordId,
            ProtectedField field,
            byte[] encryptedCpf
    ) {
        validateField(field);

        return Cpf.normalize(
                protection.recoverText(
                        institutionId,
                        recordId,
                        field,
                        Objects.requireNonNull(encryptedCpf)
                )
        );
    }

    public byte[] index(UUID institutionId, String cpf) {
        return protection.cpfIndex(
                institutionId,
                Cpf.normalize(cpf)
        );
    }

    public boolean matches(
            UUID institutionId,
            String cpf,
            byte[] expectedIndex
    ) {
        return MessageDigest.isEqual(
                index(institutionId, cpf),
                Objects.requireNonNull(expectedIndex)
        );
    }

    private void validateField(ProtectedField field) {
        if (field != ProtectedField.STUDENT_CPF
                && field != ProtectedField.GUARDIAN_CPF
                && field != ProtectedField.USER_CPF) {

            throw new IllegalArgumentException("Invalid CPF protection field");
        }
    }
}