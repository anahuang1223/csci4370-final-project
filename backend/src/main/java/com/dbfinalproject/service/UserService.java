package com.dbfinalproject.service;

import com.dbfinalproject.exception.ApiException;
import com.dbfinalproject.model.User;
import com.dbfinalproject.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class UserService {

    private static final Pattern EMAIL_PATTERN =
        Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final DateTimeFormatter TIMESTAMP_FORMATTER =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = new BCryptPasswordEncoder();
    }

    public Map<String, Object> register(String rawEmail, String rawPassword, String confirmPassword, String rawUsername)
            throws SQLException {
        String email = normalizeEmail(rawEmail);
        String username = normalizeUsername(rawUsername);

        validateEmail(email);
        validateUsername(username);
        validatePassword(rawPassword);

        if (confirmPassword != null && !rawPassword.equals(confirmPassword)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Passwords do not match.");
        }

        if (userRepository.findByEmail(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }

        String passwordHash = passwordEncoder.encode(rawPassword);
        int userId = userRepository.insertUser(email, passwordHash, username);

        User created = userRepository.findById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to load created user."));
        return toUserMap(created);
    }

    public Map<String, Object> authenticate(String rawEmail, String rawPassword) throws SQLException {
        String email = normalizeEmail(rawEmail);
        if (email.isEmpty() || rawPassword == null || rawPassword.isEmpty()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }

        Optional<User> userOpt = userRepository.findByEmail(email);
        if (userOpt.isEmpty() || !passwordEncoder.matches(rawPassword, userOpt.get().password())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }

        return toUserMap(userOpt.get());
    }

    public Map<String, Object> getProfile(int userId) throws SQLException {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User session is no longer valid."));
        return toUserMap(user);
    }

    public Map<String, Object> updateProfile(int userId, String rawEmail, String rawUsername) throws SQLException {
        User existing = userRepository.findById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User session is no longer valid."));

        String email;
        if (rawEmail != null) {
            email = normalizeEmail(rawEmail);
        } else {
            email = existing.email();
        }

        String username;
        if (rawUsername != null) {
            username = normalizeUsername(rawUsername);
        } else {
            username = existing.username();
        }

        validateEmail(email);
        validateUsername(username);

        if (!email.equals(existing.email()) && userRepository.findByEmail(email).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }

        boolean updated = userRepository.updateProfile(userId, email, username);
        if (!updated) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to update profile.");
        }

        User refreshed = userRepository.findById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to load updated profile."));
        return toUserMap(refreshed);
    }

    public void changePassword(int userId, String currentPassword, String newPassword, String confirmNewPassword)
            throws SQLException {
        if (currentPassword == null || currentPassword.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Current password is required.");
        }
        validatePassword(newPassword);

        if (confirmNewPassword != null && !newPassword.equals(confirmNewPassword)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "New passwords do not match.");
        }

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User session is no longer valid."));

        if (!passwordEncoder.matches(currentPassword, user.password())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Current password is incorrect.");
        }

        String newHash = passwordEncoder.encode(newPassword);
        boolean updated = userRepository.updatePassword(userId, newHash);
        if (!updated) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to update password.");
        }
    }

    public void deleteAccount(int userId, String password) throws SQLException {
        if (password == null || password.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password confirmation is required to delete account.");
        }

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User session is no longer valid."));

        if (!passwordEncoder.matches(password, user.password())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Incorrect password.");
        }

        boolean deleted = userRepository.deleteAccountTransaction(userId);
        if (!deleted) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to delete account.");
        }
    }

    private Map<String, Object> toUserMap(User user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("userId", user.userId());
        map.put("email", user.email());
        map.put("username", user.username());
        if (user.createdAt() != null) {
            map.put("createdAt", user.createdAt().format(TIMESTAMP_FORMATTER));
        } else {
            map.put("createdAt", null);
        }
        return map;
    }

    public String normalizeEmail(String email) {
        if (email == null) {
            return "";
        }
        return email.trim().toLowerCase();
    }

    private String normalizeUsername(String username) {
        if (username == null) {
            return "";
        }
        return username.trim();
    }

    private void validateEmail(String email) {
        if (email.isEmpty() || email.length() > 254 || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please enter a valid email address.");
        }
    }

    private void validateUsername(String username) {
        if (username.isEmpty() || username.length() > 100) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Username must be between 1 and 100 characters.");
        }
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 8) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password must be at least 8 characters long.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password must not exceed 72 bytes.");
        }
    }
}
