package com.github.caetanoog18.conectatea.student.api;

import com.github.caetanoog18.conectatea.student.api.dto.StudentPortraitResponse;
import com.github.caetanoog18.conectatea.student.application.StudentPortraitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/me/students/{studentId}/portrait")
@Tag(
        name = "Student portraits",
        description = "Gerenciamento das fotografias dos estudantes"
)
public class StudentPortraitController {
    private final StudentPortraitService portraitService;

    public StudentPortraitController(StudentPortraitService portraitService) {
        this.portraitService = portraitService;
    }

    @Operation(
            operationId = "getStudentPortrait",
            summary = "Consultar fotografia do estudante",
            description = """
                    Retorna a fotografia e a idade atual do estudante,
                    considerando a instituição e as permissões de acesso.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Consulta realizada com sucesso"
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
                    responseCode = "404",
                    description = "Estudante não encontrado"
            )
    })
    @GetMapping
    @PreAuthorize("""
            hasAnyRole(
                'ADMINISTRATOR',
                'PEDAGOGICAL_COORDINATOR',
                'TEACHER',
                'AEE_TEACHER',
                'PSYCHOLOGIST',
                'PHYSICIAN'
            )
            """)
    public ResponseEntity<StudentPortraitResponse> read(
            @PathVariable UUID studentId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        StudentPortraitResponse response =
                portraitService.findByStudentId(
                        studentId,
                        jwt.getSubject()
                );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }

    @Operation(
            operationId = "saveStudentPortrait",
            summary = "Cadastrar ou atualizar fotografia do estudante",
            description = """
                    Permite cadastrar ou substituir a fotografia do estudante.
                    São aceitas imagens JPEG e PNG de até 2 MiB.
                    A fotografia é normalizada para 256 por 256 pixels.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Fotografia salva com sucesso"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Imagem inválida"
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
                    responseCode = "404",
                    description = "Estudante não encontrado"
            ),
            @ApiResponse(
                    responseCode = "413",
                    description = "Arquivo acima do limite permitido"
            )
    })
    @PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("""
            hasAnyRole(
                'ADMINISTRATOR',
                'PEDAGOGICAL_COORDINATOR'
            )
            """)
    public ResponseEntity<Void> save(
            @PathVariable UUID studentId,
            @RequestParam("file") MultipartFile file
    ) {
        portraitService.save(studentId, file);

        return ResponseEntity.noContent().build();
    }

    @Operation(
            operationId = "deleteStudentPortrait",
            summary = "Remover fotografia do estudante",
            description = """
                    Remove a fotografia do estudante pertencente
                    à instituição atual.
                    """
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "204",
                    description = "Fotografia removida ou já inexistente"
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
                    responseCode = "404",
                    description = "Estudante não encontrado"
            )
    })
    @DeleteMapping
    @PreAuthorize("""
            hasAnyRole(
                'ADMINISTRATOR',
                'PEDAGOGICAL_COORDINATOR'
            )
            """)
    public ResponseEntity<Void> delete(@PathVariable UUID studentId) {
        portraitService.delete(studentId);

        return ResponseEntity.noContent().build();
    }
}