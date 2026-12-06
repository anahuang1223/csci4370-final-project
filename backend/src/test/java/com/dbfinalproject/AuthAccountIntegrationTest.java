package com.dbfinalproject;

import com.dbfinalproject.model.User;
import com.dbfinalproject.repository.UserRepository;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class AuthAccountIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.webApplicationContext).build();
    }

    @Test
    void fullAuthAndAccountLifecycle() throws Exception {
        String email = "test_" + UUID.randomUUID() + "@example.com";
        String initialPassword = "Password123!";
        String updatedPassword = "NewPassword456!";

        // 1. Unauthenticated request to private route -> 401
        mockMvc.perform(get("/api/auth/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").exists());

        // 2. Fetch CSRF token
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").exists())
            .andReturn();
        MockHttpSession session = (MockHttpSession) csrfResult.getRequest().getSession(false);
        assertNotNull(session);
        String csrfToken = (String) session.getAttribute("CSRF_TOKEN");
        assertNotNull(csrfToken);

        // 3. Register without CSRF -> 403
        String registerJson = """
            {"email":"%s","password":"%s","confirmPassword":"%s","username":"MemberOne"}
            """.formatted(email, initialPassword, initialPassword);

        mockMvc.perform(post("/api/auth/register")
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerJson))
            .andExpect(status().isForbidden());

        // 4. Reject password exceeding 72 bytes -> 400
        String tooLongPass = "a".repeat(73);
        String longPassJson = """
            {"email":"%s","password":"%s","confirmPassword":"%s","username":"MemberOne"}
            """.formatted(email, tooLongPass, tooLongPass);

        mockMvc.perform(post("/api/auth/register")
                .session(session)
                .header("X-CSRF-TOKEN", csrfToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(longPassJson))
            .andExpect(status().isBadRequest());

        // 5. Register valid user -> 201 (does NOT auto-login)
        mockMvc.perform(post("/api/auth/register")
                .session(session)
                .header("X-CSRF-TOKEN", csrfToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerJson))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.email").value(email))
            .andExpect(jsonPath("$.username").value("MemberOne"))
            .andExpect(jsonPath("$.userId").isNumber())
            .andExpect(jsonPath("$.password").doesNotExist());

        // Confirm registration did not log user in
        mockMvc.perform(get("/api/auth/me").session(session))
            .andExpect(status().isUnauthorized());

        Optional<User> stored = userRepository.findByEmail(email);
        assertTrue(stored.isPresent());
        assertNotEquals(initialPassword, stored.get().password());
        assertTrue(stored.get().password().startsWith("$2"));
        int userId = stored.get().userId();

        // 6. Duplicate registration -> 409
        mockMvc.perform(post("/api/auth/register")
                .session(session)
                .header("X-CSRF-TOKEN", csrfToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerJson))
            .andExpect(status().isConflict());

        // 7. Login with wrong password -> 401
        String oldSessionId = session.getId();
        mockMvc.perform(post("/api/auth/login")
                .session(session)
                .header("X-CSRF-TOKEN", csrfToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"WrongPass!\"}"))
            .andExpect(status().isUnauthorized());

        // 8. Login with valid credentials -> 200 and session ID renewed
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                .session(session)
                .header("X-CSRF-TOKEN", csrfToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email.toUpperCase() + "\",\"password\":\"" + initialPassword + "\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(email))
            .andReturn();

        HttpSession renewedSession = loginRes.getRequest().getSession(false);
        assertNotNull(renewedSession);
        assertNotEquals(oldSessionId, renewedSession.getId());
        MockHttpSession authSession = (MockHttpSession) renewedSession;
        String authCsrf = (String) authSession.getAttribute("CSRF_TOKEN");

        // 9. Update profile via PUT /api/account -> 200
        mockMvc.perform(put("/api/account")
                .session(authSession)
                .header("X-CSRF-TOKEN", authCsrf)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"username\":\"UpdatedMemberOne\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("UpdatedMemberOne"));

        // 10. Change password -> 204
        String changePassJson = """
            {"currentPassword":"%s","newPassword":"%s"}
            """.formatted(initialPassword, updatedPassword);

        mockMvc.perform(put("/api/account/password")
                .session(authSession)
                .header("X-CSRF-TOKEN", authCsrf)
                .contentType(MediaType.APPLICATION_JSON)
                .content(changePassJson))
            .andExpect(status().isNoContent());

        // 11. Logout -> 204 and invalidates session
        mockMvc.perform(post("/api/auth/logout")
                .session(authSession)
                .header("X-CSRF-TOKEN", authCsrf))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me").session(authSession))
            .andExpect(status().isUnauthorized());

        // 12. Re-login with new password and delete account -> 204
        MvcResult reloginCsrfRes = mockMvc.perform(get("/api/auth/csrf")).andReturn();
        MockHttpSession reloginSession = (MockHttpSession) reloginCsrfRes.getRequest().getSession(false);
        String reloginCsrf = (String) reloginSession.getAttribute("CSRF_TOKEN");

        MvcResult reloginRes = mockMvc.perform(post("/api/auth/login")
                .session(reloginSession)
                .header("X-CSRF-TOKEN", reloginCsrf)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + updatedPassword + "\"}"))
            .andExpect(status().isOk())
            .andReturn();

        MockHttpSession finalSession = (MockHttpSession) reloginRes.getRequest().getSession(false);
        String finalCsrf = (String) finalSession.getAttribute("CSRF_TOKEN");

        try (Connection conn = dataSource.getConnection();
             PreparedStatement receiptStmt = conn.prepareStatement(
                 "INSERT INTO Receipts (user_id, file_name) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS);
             PreparedStatement productStmt = conn.prepareStatement(
                 "INSERT INTO User_Products (user_id, product_name) VALUES (?, ?)")) {
            receiptStmt.setInt(1, userId);
            receiptStmt.setString(2, "test_receipt.pdf");
            receiptStmt.executeUpdate();

            productStmt.setInt(1, userId);
            productStmt.setString(2, "Test Blender");
            productStmt.executeUpdate();
        }

        mockMvc.perform(delete("/api/account")
                .session(finalSession)
                .header("X-CSRF-TOKEN", finalCsrf)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"" + updatedPassword + "\"}"))
            .andExpect(status().isNoContent());

        assertTrue(userRepository.findById(userId).isEmpty());
    }
}
