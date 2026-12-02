package com.dbfinalproject.controller;

import com.dbfinalproject.service.AnalyticsService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;
import jakarta.servlet.http.HttpSession;
import java.sql.SQLException;

import java.util.Map;

/**
 * AnalyticsController handles the HTTP requests for inventory analytics.
 */
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    // Constructor
    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    /**
     * Gets the current user's ID from the session.
     */
    private int getUserId(HttpSession session) {

        Object userId = session.getAttribute("userId");

        if (!(userId instanceof Integer)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required.");
        }

        return (Integer) userId;
    }

    /**
     * Gets the analytics statistics for the current user's inventory.
     */
    @GetMapping
    public Map<String, Object> getAnalytics(HttpSession session) throws SQLException {

        int userId = getUserId(session);

        return analyticsService.getAnalytics(userId);
    }
}