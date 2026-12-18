package com.github.caetanoog18.conectatea.support;

import com.github.caetanoog18.conectatea.identity.domain.User;
import org.junit.jupiter.api.AfterEach;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public abstract class AuthenticatedSchoolTest {
    protected void authenticate(User user) {
        Jwt token = Jwt.withTokenValue("test")
                .header("alg", "none")
                .subject(user.getEmail())
                .build();

        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(token, java.util.List.of())
        );
    }

    @AfterEach
    protected void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }
}