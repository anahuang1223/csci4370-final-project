package com.dbfinalproject.controller;

import com.dbfinalproject.security.SessionAuthHelper;
import com.dbfinalproject.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.SQLException;
import java.util.Map;

@RestController
@RequestMapping("/api/account")
public class AccountController {

    private final UserService userService;
    private final SessionAuthHelper sessionAuthHelper;

    public AccountController(UserService userService, SessionAuthHelper sessionAuthHelper) {
        this.userService = userService;
        this.sessionAuthHelper = sessionAuthHelper;
    }

    @PutMapping
    public Map<String, Object> updateProfile(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) throws SQLException {
        int userId = sessionAuthHelper.requireCurrentUserId(request);
        String email = asString(body.get("email"));
        String username = asString(body.get("username"));
        return userService.updateProfile(userId, email, username);
    }

    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) throws SQLException {
        int userId = sessionAuthHelper.requireCurrentUserId(request);
        String currentPassword = asString(body.get("currentPassword"));
        String newPassword = asString(body.get("newPassword"));
        String confirmNewPassword = asString(body.get("confirmNewPassword"));

        userService.changePassword(userId, currentPassword, newPassword, confirmNewPassword);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) throws SQLException {
        int userId = sessionAuthHelper.requireCurrentUserId(request);
        String password = asString(body.get("password"));

        userService.deleteAccount(userId, password);
        sessionAuthHelper.invalidateSession(request);
        return ResponseEntity.noContent().build();
    }

    private String asString(Object value) {
        if (value == null) {
            return null;
        }
        return value.toString();
    }
}
