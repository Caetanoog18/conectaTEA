package com.github.caetanoog18.conectatea.identity.session;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Set;

public final class BrowserSessionFilter extends OncePerRequestFilter {
    private static final Set<String> PUBLIC = Set.of(
            "/api/session/login",
            "/api/session/refresh",
            "/api/session/logout",
            "/api/invitations/accept"
    );

    private final BrowserSessions sessions;

    public BrowserSessionFilter(BrowserSessions sessions) {
        this.sessions = sessions;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain
    ) throws IOException, ServletException {

        String path = request.getRequestURI()
                .substring(request.getContextPath().length());

        String access = cookie(request, "ct-access");
        String context = request.getHeader("X-Session-Context");

        boolean sessionRoute = path.startsWith("/api/session/");

        if (!path.startsWith("/api/")
                || (!sessionRoute && (
                request.getHeader("Authorization") != null
                        || (access == null && context == null)
        ))) {
            chain.doFilter(request, response);
            return;
        }

        response.setHeader("Cache-Control", "no-store");

        String site = request.getHeader("Sec-Fetch-Site");

        if (context == null
                || context.isBlank()
                || (site != null && !site.equals("same-origin"))) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        if (PUBLIC.contains(path)) {
            chain.doFilter(request, response);
            return;
        }

        var result = sessions.find(access);

        if (result.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        var profile = result.get();

        boolean restoring = path.equals("/api/session/current")
                && context.equals("restore");

        if (!restoring
                && !profile.contextId().toString().equals(context)) {
            response.setHeader("X-Session-Changed", "true");
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            return;
        }

        boolean directory = path.equals("/api/me/institutions")
                && request.getMethod().equals("GET");

        boolean creation = path.equals("/api/institution")
                && request.getMethod().equals("POST");

        if (profile.institutionId() == null
                && !sessionRoute
                && !directory
                && !creation) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        Jwt.Builder jwt = Jwt.withTokenValue("browser")
                .header("typ", "session")
                .subject(profile.email())
                .claim("roles", List.of(profile.role()));

        if (profile.institutionId() != null) {
            jwt.claim(
                    "institution_id",
                    profile.institutionId().toString()
            );
        }

        var authority = new SimpleGrantedAuthority(
                "ROLE_" + profile.role()
        );

        var authentication = new JwtAuthenticationToken(
                jwt.build(),
                List.of(authority)
        );

        SecurityContextHolder.getContext()
                .setAuthentication(authentication);

        request.setAttribute("browserProfile", profile);

        chain.doFilter(request, response);
    }

    static String cookie(HttpServletRequest request, String name) {
        if (request.getCookies() == null) {
            return null;
        }

        for (Cookie cookie : request.getCookies()) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }

        return null;
    }
}