package com.github.caetanoog18.conectatea.identity.invitation;

import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SendInvitationRequest(
        @NotBlank
        @Email
        @Size(max = 254)
        String email,

        @NotNull
        UserRole role
) { }