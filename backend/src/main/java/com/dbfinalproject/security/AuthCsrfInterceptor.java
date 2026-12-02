package com.dbfinalproject.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;

@Component
public class AuthCsrfInterceptor implements HandlerInterceptor {

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");
    private static final Set<String> PUBLIC_PATHS = Set.of(
        "/api/health",
        "/api/auth/login",
        "/api/auth/register",
        "/api/auth/csrf"
    );

    private final SessionAuthHelper sessionAuthHelper;

    public AuthCsrfInterceptor(SessionAuthHelper sessionAuthHelper) {
        this.sessionAuthHelper = sessionAuthHelper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        String method = request.getMethod();
        if (HttpMethod.OPTIONS.matches(method)) {
            return true;
        }

        String path = request.getRequestURI();

        // Enforce CSRF on all state-changing requests (including login/register)
        if (!SAFE_METHODS.contains(method)) {
            if (!isValidCsrf(request)) {
                writeJsonError(response, HttpServletResponse.SC_FORBIDDEN, "Invalid or missing CSRF token.");
                return false;
            }
        }

        if (PUBLIC_PATHS.contains(path)) {
            return true;
        }

        // Enforce authentication on all private /api/** endpoints
        if (sessionAuthHelper.getCurrentUserId(request).isEmpty()) {
            writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required.");
            return false;
        }

        return true;
    }

    private boolean isValidCsrf(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return false;
        }
        Object expectedObj = session.getAttribute(SessionAuthHelper.SESSION_CSRF_TOKEN);
        String provided = request.getHeader(SessionAuthHelper.CSRF_HEADER_NAME);

        if (!(expectedObj instanceof String expected) || expected.isEmpty() || provided == null || provided.isEmpty()) {
            return false;
        }
        return MessageDigest.isEqual(
            expected.getBytes(StandardCharsets.UTF_8),
            provided.getBytes(StandardCharsets.UTF_8)
        );
    }

    private void writeJsonError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
