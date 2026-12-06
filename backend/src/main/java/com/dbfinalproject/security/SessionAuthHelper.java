package com.dbfinalproject.security;

import com.dbfinalproject.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;

@Component
public class SessionAuthHelper {

    public static final String SESSION_USER_ID = "USER_ID";
    public static final String SESSION_CSRF_TOKEN = "CSRF_TOKEN";
    public static final String CSRF_HEADER_NAME = "X-CSRF-TOKEN";

    private final SecureRandom secureRandom = new SecureRandom();

    public void establishAuthenticatedSession(HttpServletRequest request, int userId) {
        HttpSession existing = request.getSession(false);
        if (existing != null) {
            existing.invalidate();
        }
        HttpSession freshSession = request.getSession(true);
        freshSession.setAttribute(SESSION_USER_ID, userId);
        freshSession.setAttribute(SESSION_CSRF_TOKEN, generateToken());
    }

    public String getOrCreateCsrfToken(HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        Object existing = session.getAttribute(SESSION_CSRF_TOKEN);
        if (existing instanceof String token && !token.isEmpty()) {
            return token;
        }
        String token = generateToken();
        session.setAttribute(SESSION_CSRF_TOKEN, token);
        return token;
    }

    public Optional<Integer> getCurrentUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return Optional.empty();
        }
        Object attr = session.getAttribute(SESSION_USER_ID);
        if (attr instanceof Integer userId) {
            return Optional.of(userId);
        }
        return Optional.empty();
    }

    public int requireCurrentUserId(HttpServletRequest request) {
        return getCurrentUserId(request)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required."));
    }

    public void invalidateSession(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
