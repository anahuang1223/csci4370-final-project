package com.dbfinalproject.controller;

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

    @GetMapping("/csrf")
    public Map<String, String> csrf(HttpServletRequest request) {
        String token = sessionAuthHelper.getOrCreateCsrfToken(request);
        return Map.of("token", token);
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@RequestBody Map<String, Object> body)
            throws SQLException {
        String email = asString(body.get("email"));
        String password = asString(body.get("password"));
        String confirmPassword = asString(body.get("confirmPassword"));
        String username = asString(body.get("username"));

        Map<String, Object> user = userService.register(email, password, confirmPassword, username);
        return ResponseEntity.status(HttpStatus.CREATED).body(user);
    }

    @PostMapping("/login")
    public Map<String, Object> login(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) throws SQLException {
        String email = asString(body.get("email"));
        String password = asString(body.get("password"));

        Map<String, Object> user = userService.authenticate(email, password);
        int userId = ((Number) user.get("userId")).intValue();
        sessionAuthHelper.establishAuthenticatedSession(request, userId);

        return user;
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        sessionAuthHelper.invalidateSession(request);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public Map<String, Object> me(HttpServletRequest request) throws SQLException {
        int userId = sessionAuthHelper.requireCurrentUserId(request);
        return userService.getProfile(userId);
    }

    private String asString(Object value) {
        if (value == null) {
            return null;
        }
        return value.toString();
    }
}
