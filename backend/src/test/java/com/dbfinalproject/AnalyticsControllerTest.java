package com.dbfinalproject;

import com.dbfinalproject.controller.AnalyticsController;
import com.dbfinalproject.controller.GlobalExceptionHandler;
import com.dbfinalproject.security.SessionAuthHelper;
import com.dbfinalproject.service.AnalyticsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class AnalyticsControllerTest {

    private AnalyticsService analyticsService;
    private MockMvc mockMvc;
    private MockHttpSession session;
    private final int testUserId = 1;

    @BeforeEach
    public void setUp() {
        analyticsService = mock(AnalyticsService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new AnalyticsController(analyticsService, new SessionAuthHelper())).setControllerAdvice(new GlobalExceptionHandler()).build();
        session = new MockHttpSession();
        session.setAttribute(SessionAuthHelper.SESSION_USER_ID, testUserId);
    }

    @Test
    public void testGetAnalytics() throws Exception {
        when(analyticsService.getAnalytics(testUserId)).thenReturn(Map.of(
            "totalProducts", 4,
            "matchedProducts", 2,
            "totalMatches", 3,
            "newAlerts", 1,
            "productsByBrand", List.of(
                Map.of("brand", "Dell", "count", 3),
                Map.of("brand", "Unknown", "count", 1)
            )
        ));

        mockMvc.perform(get("/api/analytics").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalProducts").value(4))
            .andExpect(jsonPath("$.matchedProducts").value(2))
            .andExpect(jsonPath("$.totalMatches").value(3))
            .andExpect(jsonPath("$.newAlerts").value(1))
            .andExpect(jsonPath("$.productsByBrand.length()").value(2))
            .andExpect(jsonPath("$.productsByBrand[0].brand").value("Dell"))
            .andExpect(jsonPath("$.productsByBrand[0].count").value(3))
            .andExpect(jsonPath("$.productsByBrand[1].brand").value("Unknown"))
            .andExpect(jsonPath("$.productsByBrand[1].count").value(1));
    }

    @Test
    public void testEmptyAnalytics() throws Exception {
        when(analyticsService.getAnalytics(testUserId)).thenReturn(Map.of(
            "totalProducts", 0,
            "matchedProducts", 0,
            "totalMatches", 0,
            "newAlerts", 0,
            "productsByBrand", List.of()
        ));

        mockMvc.perform(get("/api/analytics").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalProducts").value(0))
            .andExpect(jsonPath("$.matchedProducts").value(0))
            .andExpect(jsonPath("$.totalMatches").value(0))
            .andExpect(jsonPath("$.newAlerts").value(0))
            .andExpect(jsonPath("$.productsByBrand").isArray())
            .andExpect(jsonPath("$.productsByBrand").isEmpty());
    }

    @Test
    public void testAnalyticsUsesSessionUserId() throws Exception {
        int otherUserId = 2;
        session.setAttribute(SessionAuthHelper.SESSION_USER_ID, otherUserId);
        when(analyticsService.getAnalytics(otherUserId)).thenReturn(Map.of(
            "totalProducts", 0,
            "matchedProducts", 0,
            "totalMatches", 0,
            "newAlerts", 0,
            "productsByBrand", List.of()
        ));

        mockMvc.perform(get("/api/analytics").session(session)).andExpect(status().isOk());
        verify(analyticsService).getAnalytics(otherUserId);
        verifyNoMoreInteractions(analyticsService);
    }

    @Test
    public void testGetAnalyticsWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/analytics")).andExpect(status().isUnauthorized());
        verifyNoInteractions(analyticsService);
    }

    @Test
    public void testInvalidSessionUserIdType() throws Exception {
        session.setAttribute(SessionAuthHelper.SESSION_USER_ID, "1");

        mockMvc.perform(get("/api/analytics").session(session)).andExpect(status().isUnauthorized());

        verifyNoInteractions(analyticsService);
    }
}
