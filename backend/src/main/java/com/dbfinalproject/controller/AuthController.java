package com.dbfinalproject.controller;

import com.dbfinalproject.model.UserResponse;
import com.dbfinalproject.security.SessionAuthHelper;
import com.dbfinalproject.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.SQLException;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final SessionAuthHelper sessionAuthHelper;

    public AuthController(UserService userService, SessionAuthHelper sessionAuthHelper) {
        this.userService = userService;
        this.sessionAuthHelper = sessionAuthHelper;
    }

    public record RegisterRequest(
        String email,
        String password,
        String confirmPassword,
        String username
    ) {}

    public record LoginRequest(
        String email,
        String password
    ) {}

    @GetMapping("/csrf")
    public Map<String, String> csrf(HttpServletRequest request) {
        String token = sessionAuthHelper.getOrCreateCsrfToken(request);
        return Map.of(
            "csrfToken", token,
            "headerName", SessionAuthHelper.CSRF_HEADER_NAME
        );
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(
            @RequestBody RegisterRequest body,
            HttpServletRequest request) throws SQLException {
        UserResponse user = userService.register(
            body.email(),
            body.password(),
            body.confirmPassword(),
            body.username()
        );
        sessionAuthHelper.establishAuthenticatedSession(request, user.user_id());
        String csrfToken = sessionAuthHelper.getOrCreateCsrfToken(request);

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(Map.of(
                "user", user,
                "csrfToken", csrfToken
            ));
    }

    @PostMapping("/login")
    public Map<String, Object> login(
            @RequestBody LoginRequest body,
            HttpServletRequest request) throws SQLException {
        UserResponse user = userService.authenticate(body.email(), body.password());
        sessionAuthHelper.establishAuthenticatedSession(request, user.user_id());
        String csrfToken = sessionAuthHelper.getOrCreateCsrfToken(request);

        return Map.of(
            "user", user,
            "csrfToken", csrfToken
        );
    }

    @PostMapping("/logout")
    public Map<String, String> logout(HttpServletRequest request) {
        sessionAuthHelper.invalidateSession(request);
        return Map.of("message", "Logged out successfully.");
    }

    @GetMapping("/me")
    public Map<String, Object> me(HttpServletRequest request) throws SQLException {
        int userId = sessionAuthHelper.requireCurrentUserId(request);
        UserResponse user = userService.getProfile(userId);
        String csrfToken = sessionAuthHelper.getOrCreateCsrfToken(request);

        return Map.of(
            "user", user,
            "csrfToken", csrfToken
        );
    }
}
