package com.github.caetanoog18.conectatea.observation.api.dto;

import com.github.caetanoog18.conectatea.identity.domain.UserRole;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Set;

public record CreateObservationRequest(

        @Schema(
                description = "Título curto da observação",
                example = "Acompanhamento clínico"
        )
        @NotBlank
        @Size(max = 120)
        String title,

        @Schema(
                description = "Descrição profissional da observação",
                example = "Orientações para acompanhamento."
        )
        @NotBlank
        @Size(max = 5000)
        String content,

        @Schema(
                description = "Momento da ocorrência",
                type = "string",
                format = "date-time"
        )
        @NotNull
        @PastOrPresent
        Instant occurredAt,

        @Schema(
                description = """
                        Equipes autorizadas pelo médico autor.
                        Uma lista vazia mantém a observação privada.
                        Somente médicos podem informar este campo.
                        """
        )
        @Size(max = 5)
        Set<@NotNull UserRole> visibleTo

) {

        public CreateObservationRequest(
                String title,
                String content,
                Instant occurredAt
        ) {
                this(
                        title,
                        content,
                        occurredAt,
                        null
                );
        }
}