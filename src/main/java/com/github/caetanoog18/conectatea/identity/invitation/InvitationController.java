package com.github.caetanoog18.conectatea.identity.invitation;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/invitations")
@Tag(
        name = "Convites",
        description = "Gerenciamento de convites para cadastro"
)
public class InvitationController {
    private final InvitationService invitations;

    public InvitationController(InvitationService invitations) {
        this.invitations = invitations;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMINISTRATOR')")
    @Operation(
            operationId = "sendInvitation",
            summary = "Enviar convite de cadastro",
            responses = {
                    @ApiResponse(
                            responseCode = "204",
                            description = "Convite registrado para entrega"
                    ),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Dados inválidos"
                    ),
                    @ApiResponse(
                            responseCode = "401",
                            description = "Autenticação necessária"
                    ),
                    @ApiResponse(
                            responseCode = "403",
                            description = "Acesso negado"
                    ),
                    @ApiResponse(
                            responseCode = "409",
                            description = "Conflito de cadastro"
                    ),
                    @ApiResponse(
                            responseCode = "503",
                            description = "Serviço de e-mail indisponível"
                    )
            }
    )
    public ResponseEntity<Void> send(@Valid @RequestBody SendInvitationRequest request) {
        invitations.send(request);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/accept")
    @SecurityRequirements
    @Operation(
            operationId = "acceptInvitation",
            summary = "Concluir cadastro por convite",
            responses = {
                    @ApiResponse(
                            responseCode = "204",
                            description = "Cadastro concluído"
                    ),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Dados inválidos"
                    ),
                    @ApiResponse(
                            responseCode = "409",
                            description = "Conflito de cadastro"
                    ),
                    @ApiResponse(
                            responseCode = "410",
                            description = "Convite indisponível"
                    )
            }
    )
    public ResponseEntity<Void> accept(@Valid @RequestBody AcceptInvitationRequest request) {
        UUID requestId = invitations.accept(request);

        return ResponseEntity.noContent()
                .header("X-Request-ID", requestId.toString())
                .build();
    }
}