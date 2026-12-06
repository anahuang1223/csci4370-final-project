package com.dbfinalproject.controller;

import com.dbfinalproject.service.AnalyticsService;
import com.dbfinalproject.security.SessionAuthHelper;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.SQLException;

import java.util.Map;

/**
 * AnalyticsController handles the HTTP requests for inventory analytics.
 */
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final SessionAuthHelper sessionAuthHelper;

    // Constructor
    public AnalyticsController(AnalyticsService analyticsService, SessionAuthHelper sessionAuthHelper) {
        this.analyticsService = analyticsService;
        this.sessionAuthHelper = sessionAuthHelper;
    }

    /**
     * Gets the analytics statistics for the current user's inventory.
     */
    @GetMapping
    public Map<String, Object> getAnalytics(HttpServletRequest request) throws SQLException {

        int userId = sessionAuthHelper.requireCurrentUserId(request);

        return analyticsService.getAnalytics(userId);
    }
}