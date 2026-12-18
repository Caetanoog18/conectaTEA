package com.github.caetanoog18.conectatea.institution.api;

import com.github.caetanoog18.conectatea.identity.api.dto.TokenResponse;
import com.github.caetanoog18.conectatea.identity.application.TokenService;
import com.github.caetanoog18.conectatea.institution.application.InstitutionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/me/institutions")
@Tag(name = "School access")
public class SchoolAccessController {
    private final InstitutionService institutions;
    private final TokenService tokens;

    public SchoolAccessController(InstitutionService institutions, TokenService tokens) {
        this.institutions = institutions;
        this.tokens = tokens;
    }

    public record MemberRequest(@NotBlank @Email @Size(max = 254) String email) {
    }

    @GetMapping
    @Operation(operationId = "listMyInstitutions", summary = "List active school memberships")
    public InstitutionService.Directory directory() {
        return institutions.directory();
    }

    @PostMapping("/{institutionId}/select")
    @Operation(operationId = "selectInstitution", summary = "Select an authorized school")
    public ResponseEntity<TokenResponse> select(
            @PathVariable UUID institutionId,
            @AuthenticationPrincipal Jwt token
    ) {
        institutions.requireSelection(institutionId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(tokens.selectInstitution(token, institutionId));
    }

    @PostMapping("/{institutionId}/members")
    @Operation(operationId = "addInstitutionMember", summary = "Link an existing account to a school")
    public ResponseEntity<Void> addMember(
            @PathVariable UUID institutionId,
            @Valid @RequestBody MemberRequest request
    ) {
        institutions.addMember(institutionId, request.email());
        return ResponseEntity.noContent().build();
    }
}