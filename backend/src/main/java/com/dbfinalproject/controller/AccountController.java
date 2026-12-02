package com.dbfinalproject.controller;

import com.dbfinalproject.model.UserResponse;
import com.dbfinalproject.security.SessionAuthHelper;
import com.dbfinalproject.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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

    public record UpdateProfileRequest(
        String email,
        String username
    ) {}

    public record ChangePasswordRequest(
        String currentPassword,
        String newPassword,
        String confirmNewPassword
    ) {}

    public record DeleteAccountRequest(
        String currentPassword
    ) {}

    @PatchMapping
    public Map<String, Object> updateProfile(
            @RequestBody UpdateProfileRequest body,
            HttpServletRequest request) throws SQLException {
        int userId = sessionAuthHelper.requireCurrentUserId(request);
        UserResponse updated = userService.updateProfile(userId, body.email(), body.username());
        return Map.of("user", updated);
    }

    @PutMapping("/password")
    public Map<String, String> changePassword(
            @RequestBody ChangePasswordRequest body,
            HttpServletRequest request) throws SQLException {
        int userId = sessionAuthHelper.requireCurrentUserId(request);
        userService.changePassword(
            userId,
            body.currentPassword(),
            body.newPassword(),
            body.confirmNewPassword()
        );
        return Map.of("message", "Password updated successfully.");
    }

    @DeleteMapping
    public Map<String, String> deleteAccount(
            @RequestBody DeleteAccountRequest body,
            HttpServletRequest request) throws SQLException {
        int userId = sessionAuthHelper.requireCurrentUserId(request);
        userService.deleteAccount(userId, body.currentPassword());
        sessionAuthHelper.invalidateSession(request);
        return Map.of("message", "Account deleted successfully.");
    }
}
