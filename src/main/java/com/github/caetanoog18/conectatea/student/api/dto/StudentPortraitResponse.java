package com.github.caetanoog18.conectatea.student.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Fotografia e idade do estudante")
public record StudentPortraitResponse(
        @Schema(
                description = "Fotografia JPEG codificada em Base64"
        )
        String image,

        @Schema(
                description = "Idade atual do estudante",
                example = "5 anos, 6 meses e 17 dias"
        )
        String age,

        @Schema(
                description = "Indica se o usuário pode editar a fotografia",
                example = "true"
        )
        boolean editable

) {
}