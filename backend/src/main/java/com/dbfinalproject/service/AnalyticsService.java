package com.dbfinalproject.service;

import com.dbfinalproject.repository.AnalyticsRepository;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AnalyticsService retrieves all 5 statistics and combines it in a Map.
 */
@Service
public class AnalyticsService {

    private final AnalyticsRepository analyticsRepository;

    // Constructor
    public AnalyticsService(AnalyticsRepository analyticsRepository) {
        this.analyticsRepository = analyticsRepository;
    }

    /**
     * Retrieves all 5 statistics for the current user's inventory and returns it as a Map.
     */
    public Map<String, Object> getAnalytics(int userId) throws SQLException {

        Map<String, Object> analytics = new LinkedHashMap<>();

        // Retrieves the statistics for the current user
        analytics.put("totalProducts", analyticsRepository.getTotalProducts(userId));
        analytics.put("matchedProducts", analyticsRepository.getMatchedProducts(userId));
        analytics.put("totalMatches", analyticsRepository.getTotalMatches(userId));
        analytics.put("newAlerts", analyticsRepository.getNewAlerts(userId));
        analytics.put("productsByBrand", analyticsRepository.getProductsByBrand(userId));

        return analytics;
    }
}