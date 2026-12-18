package com.github.caetanoog18.conectatea.identity.invitation;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.br.CPF;

public record AcceptInvitationRequest(
        @NotBlank
        @Pattern(regexp = "[A-Za-z0-9_-]{43}")
        @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
        String token,

        @NotBlank
        @Size(max = 120)
        String fullName,

        @NotBlank
        @CPF
        String cpf,

        @NotBlank
        @Size(min = 12, max = 64)
        @Schema(
                format = "password",
                accessMode = Schema.AccessMode.WRITE_ONLY
        )
        String password
) {
    @Override
    public String toString() {
        return "AcceptInvitationRequest[REDACTED]";
    }
}