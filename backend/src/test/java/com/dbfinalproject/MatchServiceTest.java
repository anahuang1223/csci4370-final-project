package com.dbfinalproject;

import com.dbfinalproject.repository.MatchRepository;
import com.dbfinalproject.repository.MatchRepository.SaveResult;
import com.dbfinalproject.service.MatchService;
import com.dbfinalproject.service.RecallMatcher;
import com.dbfinalproject.service.RecallMatcher.MatchResult;
import com.dbfinalproject.service.RecallMatcher.ProductInfo;
import com.dbfinalproject.service.RecallMatcher.RecallCandidate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class MatchServiceTest {

    private MatchRepository matchRepository;
    private MatchService matchService;
    private final int testUserId = 1, testMatchId = 5;

    private final RecallCandidate halwinFans = new RecallCandidate(10930,
        "Hampton Bay Halwin 52-Inch Ceiling Fans Recalled Due to Impact and Injury Hazards",
        "This recall involves Hampton Bay Halwin ceiling fans with model numbers AK396H-MBK and AK396H-BN.",
        List.of("Hampton Bay Halwin 52-inch Indoor/Outdoor Ceiling Fans"),
        List.of("Youngo Limited, of Huizhou, China"),
        List.of("840059614922", "840059615370"));

    @BeforeEach
    void setUp() {
        matchRepository = mock(MatchRepository.class);
        matchService = new MatchService(matchRepository);
    }

    private Map<String, Object> match(String status) {
        Map<String, Object> match = new LinkedHashMap<>();
        match.put("matchId", testMatchId);
        match.put("status", status);
        return match;
    }

    @SuppressWarnings("unchecked")
    private ArgumentCaptor<List<MatchResult>> resultsCaptor() {
        return ArgumentCaptor.forClass((Class<List<MatchResult>>) (Class<?>) List.class);
    }

    // ---- Recall check ----

    @Test
    void testCheckForRecallsSavesMatchesAndReturnsSummary() throws SQLException {
        ProductInfo fan = new ProductInfo(10, "Ceiling Fan", "Hampton Bay", null, "840059614922");
        when(matchRepository.findProductsForUser(testUserId)).thenReturn(List.of(fan));
        when(matchRepository.findRecallIdsByUpc("840059614922")).thenReturn(List.of(10930));
        when(matchRepository.findCandidates(List.of(10930), "hampton", List.of(), null)).thenReturn(List.of(halwinFans));
        when(matchRepository.saveMatchesForProduct(eq(testUserId), eq(fan), anyList())).thenReturn(new SaveResult(true, 1, 0));
        when(matchRepository.countMatchesForUser(testUserId)).thenReturn(1);

        Map<String, Object> summary = matchService.checkForRecalls(testUserId);

        assertEquals(1, summary.get("checkedProducts"));
        assertEquals(1, summary.get("newMatches"));
        assertEquals(1, summary.get("totalMatches"));

        ArgumentCaptor<List<MatchResult>> saved = resultsCaptor();
        verify(matchRepository).saveMatchesForProduct(eq(testUserId), eq(fan), saved.capture());
        assertEquals(1, saved.getValue().size());
        assertEquals(10930, saved.getValue().get(0).recallId());
        assertEquals(RecallMatcher.RULE_UPC, saved.getValue().get(0).rule());
    }

    @Test
    void testRepeatCheckCountsOnlyNewMatches() throws SQLException {
        ProductInfo fan = new ProductInfo(10, "Ceiling Fan", "Hampton Bay", null, null);
        when(matchRepository.findProductsForUser(testUserId)).thenReturn(List.of(fan));
        when(matchRepository.findCandidates(List.of(), "hampton", List.of(), null)).thenReturn(List.of(halwinFans));
        // The match already exists, so nothing new is inserted
        when(matchRepository.saveMatchesForProduct(eq(testUserId), eq(fan), anyList())).thenReturn(new SaveResult(true, 0, 0));
        when(matchRepository.countMatchesForUser(testUserId)).thenReturn(1);

        Map<String, Object> summary = matchService.checkForRecalls(testUserId);

        assertEquals(0, summary.get("newMatches"));
        assertEquals(1, summary.get("totalMatches"));
    }

    @Test
    void testProductWithoutBrandSearchesByKeywordsAndModel() throws SQLException {
        ProductInfo unbranded = new ProductInfo(12, "Ceiling Fan", null, "AK396H-MBK", null);
        when(matchRepository.findProductsForUser(testUserId)).thenReturn(List.of(unbranded));
        when(matchRepository.findCandidates(List.of(), null, List.of("ceiling", "fan"), "AK396H%MBK")).thenReturn(List.of(halwinFans));
        when(matchRepository.saveMatchesForProduct(eq(testUserId), eq(unbranded), anyList())).thenReturn(new SaveResult(true, 1, 0));

        matchService.checkForRecalls(testUserId);

        ArgumentCaptor<List<MatchResult>> saved = resultsCaptor();
        verify(matchRepository).saveMatchesForProduct(eq(testUserId), eq(unbranded), saved.capture());
        assertEquals(1, saved.getValue().size());
        assertEquals(RecallMatcher.RULE_MODEL, saved.getValue().get(0).rule());
    }

    @Test
    void testGenericProductSkipsCatalogAndClearsMatches() throws SQLException {
        // One-word name, no brand, no UPC and a model too short to search on its own
        ProductInfo unbranded = new ProductInfo(11, "Fan", null, "A1", null);
        when(matchRepository.findProductsForUser(testUserId)).thenReturn(List.of(unbranded));
        when(matchRepository.saveMatchesForProduct(eq(testUserId), eq(unbranded), anyList())).thenReturn(new SaveResult(true, 0, 0));

        matchService.checkForRecalls(testUserId);

        verify(matchRepository, never()).findCandidates(anyList(), any(), anyList(), any());
        verify(matchRepository, never()).findRecallIdsByUpc(anyString());
        // An empty result list is still saved so outdated matches are removed
        ArgumentCaptor<List<MatchResult>> saved = resultsCaptor();
        verify(matchRepository).saveMatchesForProduct(eq(testUserId), eq(unbranded), saved.capture());
        assertTrue(saved.getValue().isEmpty());
    }

    @Test
    void testCheckWithNoProducts() throws SQLException {
        when(matchRepository.findProductsForUser(testUserId)).thenReturn(List.of());

        Map<String, Object> summary = matchService.checkForRecalls(testUserId);

        assertEquals(0, summary.get("checkedProducts"));
        assertEquals(0, summary.get("newMatches"));
        verify(matchRepository, never()).saveMatchesForProduct(anyInt(), any(), anyList());
    }

    // ---- Listing ----

    @Test
    void testGetMatchesNormalizesStatus() throws SQLException {
        when(matchRepository.findMatches(testUserId, "VIEWED", null)).thenReturn(List.of(match("VIEWED")));
        assertEquals(1, matchService.getMatches(testUserId, " viewed ", null).size());
        verify(matchRepository).findMatches(testUserId, "VIEWED", null);
    }

    @Test
    void testGetMatchesWithoutFilters() throws SQLException {
        matchService.getMatches(testUserId, null, null);
        verify(matchRepository).findMatches(testUserId, null, null);
    }

    @Test
    void testGetMatchesRejectsUnknownStatus() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> matchService.getMatches(testUserId, "OPEN", null));
        assertEquals("status must be NEW, VIEWED or DISMISSED.", error.getMessage());
        verifyNoInteractions(matchRepository);
    }

    @Test
    void testGetMatchesRejectsInvalidProductId() {
        assertThrows(IllegalArgumentException.class, () -> matchService.getMatches(testUserId, null, 0));
        verifyNoInteractions(matchRepository);
    }

    // ---- Status changes ----

    @Test
    void testAllowedTransitions() {
        assertEquals(List.of("NEW"), MatchService.allowedCurrentStatuses("NEW"));
        assertEquals(List.of("NEW", "VIEWED"), MatchService.allowedCurrentStatuses("VIEWED"));
        assertEquals(List.of("NEW", "VIEWED", "DISMISSED"), MatchService.allowedCurrentStatuses("DISMISSED"));
    }

    @Test
    void testMarkMatchViewed() throws SQLException {
        when(matchRepository.updateStatus(testUserId, testMatchId, "VIEWED", List.of("NEW", "VIEWED"))).thenReturn(true);
        when(matchRepository.findMatchById(testUserId, testMatchId)).thenReturn(match("VIEWED"));

        assertEquals("VIEWED", matchService.updateStatus(testUserId, testMatchId, "viewed").get("status"));
        verify(matchRepository).updateStatus(testUserId, testMatchId, "VIEWED", List.of("NEW", "VIEWED"));
    }

    @Test
    void testRepeatingCurrentStatusIsAllowed() throws SQLException {
        // Even if the database reports no changed rows, the same status is accepted
        when(matchRepository.updateStatus(testUserId, testMatchId, "DISMISSED", List.of("NEW", "VIEWED", "DISMISSED"))).thenReturn(false);
        when(matchRepository.findMatchById(testUserId, testMatchId)).thenReturn(match("DISMISSED"));

        assertEquals("DISMISSED", matchService.updateStatus(testUserId, testMatchId, "DISMISSED").get("status"));
    }

    @Test
    void testDismissedMatchCannotBecomeNew() throws SQLException {
        when(matchRepository.updateStatus(testUserId, testMatchId, "NEW", List.of("NEW"))).thenReturn(false);
        when(matchRepository.findMatchById(testUserId, testMatchId)).thenReturn(match("DISMISSED"));

        IllegalStateException error = assertThrows(IllegalStateException.class, () -> matchService.updateStatus(testUserId, testMatchId, "NEW"));
        assertEquals("A DISMISSED match cannot be changed to NEW.", error.getMessage());
    }

    @Test
    void testViewedMatchCannotBecomeNew() throws SQLException {
        when(matchRepository.updateStatus(testUserId, testMatchId, "NEW", List.of("NEW"))).thenReturn(false);
        when(matchRepository.findMatchById(testUserId, testMatchId)).thenReturn(match("VIEWED"));

        assertThrows(IllegalStateException.class, () -> matchService.updateStatus(testUserId, testMatchId, "NEW"));
    }

    @Test
    void testUpdateMissingOrUnownedMatchReturnsNull() throws SQLException {
        when(matchRepository.updateStatus(anyInt(), anyInt(), anyString(), anyList())).thenReturn(false);
        when(matchRepository.findMatchById(testUserId, testMatchId)).thenReturn(null);

        assertNull(matchService.updateStatus(testUserId, testMatchId, "VIEWED"));
    }

    @Test
    void testUpdateRequiresValidStatus() {
        assertThrows(IllegalArgumentException.class, () -> matchService.updateStatus(testUserId, testMatchId, null));
        assertThrows(IllegalArgumentException.class, () -> matchService.updateStatus(testUserId, testMatchId, "REVIEWED"));
        verifyNoInteractions(matchRepository);
    }
}
