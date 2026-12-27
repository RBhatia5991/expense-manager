package com.expensemanager.security;

import com.expensemanager.entity.AppUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Enforces JWT authentication across /api/** and strict ADMIN role checks on /api/admin/**.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        Optional<AuthenticatedUser> principal = extractPrincipal(request);
        principal.ifPresent(user -> request.setAttribute(AuthenticatedUser.REQUEST_ATTR, user));

        // Public auth & telemetry endpoints do not require a JWT (though they attach userId if one is sent).
        if (isPublicApiPath(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        if (principal.isEmpty()) {
            writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized: please sign in");
            return;
        }

        // Strict RBAC guard for Admin-only routes.
        if (path.startsWith("/api/admin/") && principal.get().role() != AppUser.Role.ADMIN) {
            writeJsonError(response, HttpServletResponse.SC_FORBIDDEN, "Forbidden: admin role required");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private Optional<AuthenticatedUser> extractPrincipal(HttpServletRequest request) {
        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            return Optional.empty();
        }
        return jwtService.verifyToken(authHeader.substring(BEARER_PREFIX.length()).trim());
    }

    private boolean isPublicApiPath(String path) {
        return path.equals("/api/auth/google")
                || path.equals("/api/auth/apple")
                || path.startsWith("/api/auth/phone/")
                || path.startsWith("/api/telemetry/");
    }

    private void writeJsonError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
