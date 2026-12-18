package com.github.caetanoog18.conectatea.identity.session;

import com.github.caetanoog18.conectatea.identity.api.dto.LoginRequest;
import com.github.caetanoog18.conectatea.identity.application.AuthenticationService;
import com.github.caetanoog18.conectatea.identity.session.BrowserSessions.Credentials;
import com.github.caetanoog18.conectatea.identity.session.BrowserSessions.Profile;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static com.github.caetanoog18.conectatea.identity.session.BrowserSessionFilter.cookie;

@RestController
@RequestMapping("/api/session")
@Tag(name = "Browser sessions")
public class BrowserSessionController {

    private final AuthenticationService authentication;
    private final JwtDecoder decoder;
    private final BrowserSessions sessions;
    private final boolean secure;

    public BrowserSessionController(
            AuthenticationService authentication,
            JwtDecoder decoder,
            BrowserSessions sessions,
            @Value("${app.cookie.secure:true}") boolean secure
    ) {
        this.authentication = authentication;
        this.decoder = decoder;
        this.sessions = sessions;
        this.secure = secure;
    }

    @PostMapping("/login")
    @Operation(operationId = "browserLogin")
    public Profile login(
            @Valid @RequestBody LoginRequest body,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        var login = authentication.login(
                body,
                request.getRemoteAddr()
        );

        var credentials = sessions.open(
                decoder.decode(login.accessToken()),
                cookie(request, "ct-refresh")
        );

        return deliver(response, credentials);
    }

    @GetMapping("/current")
    @Operation(operationId = "browserCurrent")
    public Profile current(
            @RequestAttribute("browserProfile") Profile profile
    ) {
        return profile;
    }

    @PostMapping("/schools/{id}")
    @Operation(operationId = "browserSelect")
    public Profile select(
            @PathVariable UUID id,
            @RequestAttribute("browserProfile") Profile profile,
            HttpServletRequest request
    ) {
        return sessions.select(
                cookie(request, "ct-access"),
                profile.contextId(),
                id
        ).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.FORBIDDEN)
        );
    }

    @PostMapping("/refresh")
    @Operation(operationId = "browserRefresh")
    public Profile refresh(
            @RequestHeader("X-Session-Context") String context,
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        var credentials = sessions.rotate(
                cookie(request, "ct-refresh"),
                context
        ).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED)
        );

        return deliver(response, credentials);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "browserLogout")
    public void logout(
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        sessions.revoke(cookie(request, "ct-refresh"));

        write(response, "ct-access", "", "/api");
        write(response, "ct-refresh", "", "/api/session");
    }

    private Profile deliver(
            HttpServletResponse response,
            Credentials credentials
    ) {
        write(
                response,
                "ct-access",
                credentials.access(),
                "/api"
        );

        write(
                response,
                "ct-refresh",
                credentials.refresh(),
                "/api/session"
        );

        return credentials.profile();
    }

    private void write(
            HttpServletResponse response,
            String name,
            String value,
            String path
    ) {
        var cookie = ResponseCookie.from(name, value)
                .path(path)
                .secure(secure)
                .httpOnly(true)
                .sameSite("Strict");

        if (value.isEmpty()) {
            cookie.maxAge(0);
        }

        response.addHeader("Set-Cookie", cookie.build().toString());
    }
}