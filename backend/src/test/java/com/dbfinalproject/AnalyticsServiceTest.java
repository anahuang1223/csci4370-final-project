package com.dbfinalproject;

import com.dbfinalproject.repository.AnalyticsRepository;
import com.dbfinalproject.service.AnalyticsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class AnalyticsServiceTest {

    private AnalyticsRepository analyticsRepository;
    private AnalyticsService analyticsService;
    private final int testUserId = 1;

    @BeforeEach
    public void setUp() {
        analyticsRepository = mock(AnalyticsRepository.class);
        analyticsService = new AnalyticsService(analyticsRepository);
    }

    @Test
    public void testGetAnalytics() throws SQLException {
        List<Map<String, Object>> brands = List.of(
                Map.of("brand", "Dell", "count", 3),
                Map.of("brand", "Unknown", "count", 1)
        );

        when(analyticsRepository.getTotalProducts(testUserId)).thenReturn(4);
        when(analyticsRepository.getMatchedProducts(testUserId)).thenReturn(2);
        when(analyticsRepository.getTotalMatches(testUserId)).thenReturn(3);
        when(analyticsRepository.getNewAlerts(testUserId)).thenReturn(1);
        when(analyticsRepository.getProductsByBrand(testUserId)).thenReturn(brands);

        Map<String, Object> analytics = analyticsService.getAnalytics(testUserId);

        assertEquals(4, analytics.get("totalProducts"));
        assertEquals(2, analytics.get("matchedProducts"));
        assertEquals(3, analytics.get("totalMatches"));
        assertEquals(1, analytics.get("newAlerts"));
        assertEquals(brands, analytics.get("productsByBrand"));
    }

    @Test
    public void testEmptyInventory() throws SQLException {
        when(analyticsRepository.getTotalProducts(testUserId)).thenReturn(0);
        when(analyticsRepository.getMatchedProducts(testUserId)).thenReturn(0);
        when(analyticsRepository.getTotalMatches(testUserId)).thenReturn(0);
        when(analyticsRepository.getNewAlerts(testUserId)).thenReturn(0);
        when(analyticsRepository.getProductsByBrand(testUserId)).thenReturn(List.of());

        Map<String, Object> analytics = analyticsService.getAnalytics(testUserId);

        assertEquals(0, analytics.get("totalProducts"));
        assertEquals(0, analytics.get("matchedProducts"));
        assertEquals(0, analytics.get("totalMatches"));
        assertEquals(0, analytics.get("newAlerts"));
        assertEquals(List.of(), analytics.get("productsByBrand"));
    }

    @Test
    public void testAnalyticsResponseKeys() throws SQLException {
        when(analyticsRepository.getProductsByBrand(testUserId)).thenReturn(List.of());

        Map<String, Object> analytics = analyticsService.getAnalytics(testUserId);

        assertEquals(Set.of("totalProducts", "matchedProducts", "totalMatches", "newAlerts", "productsByBrand"), analytics.keySet());
    }

    @Test
    public void testAnalyticsUsesCorrectUserId() throws SQLException {
        int otherUserId = 2;
        when(analyticsRepository.getProductsByBrand(otherUserId)).thenReturn(List.of());

        analyticsService.getAnalytics(otherUserId);

        verify(analyticsRepository).getTotalProducts(otherUserId);
        verify(analyticsRepository).getMatchedProducts(otherUserId);
        verify(analyticsRepository).getTotalMatches(otherUserId);
        verify(analyticsRepository).getNewAlerts(otherUserId);
        verify(analyticsRepository).getProductsByBrand(otherUserId);
        verifyNoMoreInteractions(analyticsRepository);
    }

    @Test
    public void testDatabaseError() throws SQLException {
        SQLException exception = new SQLException("Database error");
        when(analyticsRepository.getTotalProducts(testUserId)).thenThrow(exception);

        SQLException thrown = assertThrows(SQLException.class, () -> analyticsService.getAnalytics(testUserId));

        assertSame(exception, thrown);
    }

    @Test
    public void testDatabaseErrorDuringBrandRetrieval() throws SQLException {
        SQLException exception = new SQLException("Failed to retrieve brands");
        when(analyticsRepository.getProductsByBrand(testUserId)).thenThrow(exception);

        SQLException thrown = assertThrows(SQLException.class, () -> analyticsService.getAnalytics(testUserId));

        assertSame(exception, thrown);
    }
}
