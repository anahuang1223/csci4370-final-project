package com.dbfinalproject;

import com.dbfinalproject.controller.GlobalExceptionHandler;
import com.dbfinalproject.controller.MatchController;
import com.dbfinalproject.security.SessionAuthHelper;
import com.dbfinalproject.service.MatchService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class MatchControllerTest {

    private MatchService matchService;
    private MockMvc mockMvc;
    private MockHttpSession session;

    private final int testUserId = 1;
    private final int testMatchId = 5;

    @BeforeEach
    void setUp() {
        matchService = mock(MatchService.class);
        MatchController matchController = new MatchController(matchService, new SessionAuthHelper());
        mockMvc = MockMvcBuilders.standaloneSetup(matchController).setControllerAdvice(new GlobalExceptionHandler()).build();
        session = new MockHttpSession();
        session.setAttribute(SessionAuthHelper.SESSION_USER_ID, testUserId);
    }

    private Map<String, Object> createTestMatch(String status) {
        Map<String, Object> match = new LinkedHashMap<>();
        match.put("matchId", testMatchId);
        match.put("userProductId", 10);
        match.put("productName", "Ceiling Fan");
        match.put("recallId", 10930);
        match.put("recallTitle", "Hampton Bay Halwin 52-Inch Ceiling Fans Recalled");
        match.put("recallDate", "2026-08-13");
        match.put("officialUrl", "https://www.cpsc.gov/Recalls/2026/example");
        match.put("hazards", List.of("Impact"));
        match.put("remedies", List.of("Refund"));
        match.put("matchReason", "Exact UPC match: UPC 840059614922 is listed on this recall.");
        match.put("status", status);
        match.put("matchedAt", "2026-12-05T18:00:00");
        return match;
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    // POST /api/matches/check
    @Test void testCheckForRecalls() throws Exception {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("checkedProducts", 3);
        summary.put("newMatches", 2);
        summary.put("totalMatches", 4);
        when(matchService.checkForRecalls(testUserId)).thenReturn(summary);
        mockMvc.perform(post("/api/matches/check").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.checkedProducts").value(3))
                .andExpect(jsonPath("$.newMatches").value(2))
                .andExpect(jsonPath("$.totalMatches").value(4));
        verify(matchService).checkForRecalls(testUserId);
    }

    @Test void testCheckRequiresLogin() throws Exception {
        mockMvc.perform(post("/api/matches/check")).andExpect(status().isUnauthorized());
        verifyNoInteractions(matchService);
    }

    // GET /api/matches
    @Test void testGetMatches() throws Exception {
        when(matchService.getMatches(testUserId, null, null)).thenReturn(List.of(createTestMatch("NEW")));
        mockMvc.perform(get("/api/matches").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].matchId").value(testMatchId))
                .andExpect(jsonPath("$[0].recallId").value(10930))
                .andExpect(jsonPath("$[0].hazards[0]").value("Impact"))
                .andExpect(jsonPath("$[0].status").value("NEW"));
        verify(matchService).getMatches(testUserId, null, null);
    }

    @Test void testGetMatchesWithFilters() throws Exception {
        when(matchService.getMatches(testUserId, "DISMISSED", 10)).thenReturn(List.of(createTestMatch("DISMISSED")));
        mockMvc.perform(get("/api/matches").session(session).param("status", "DISMISSED").param("userProductId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("DISMISSED"));
        verify(matchService).getMatches(testUserId, "DISMISSED", 10);
    }

    @Test void testGetMatchesWithInvalidStatus() throws Exception {
        when(matchService.getMatches(testUserId, "OPEN", null)).thenThrow(new IllegalArgumentException("status must be NEW, VIEWED or DISMISSED."));
        mockMvc.perform(get("/api/matches").session(session).param("status", "OPEN")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("status must be NEW, VIEWED or DISMISSED."));
    }

    @Test void testGetMatchesWithNoResults() throws Exception {
        when(matchService.getMatches(testUserId, null, null)).thenReturn(List.of());
        mockMvc.perform(get("/api/matches").session(session)).andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    // GET /api/matches/multiple-notices
    @Test void testGetMultipleNoticeProducts() throws Exception {
        Map<String, Object> product = new LinkedHashMap<>();
        product.put("userProductId", 10);
        product.put("productName", "Ceiling Fan");
        product.put("noticeCount", 2);
        when(matchService.getMultipleNoticeProducts(testUserId)).thenReturn(List.of(product));
        mockMvc.perform(get("/api/matches/multiple-notices").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].noticeCount").value(2));
        verify(matchService).getMultipleNoticeProducts(testUserId);
        verify(matchService, never()).getMatch(anyInt(), anyInt());
    }

    // GET /api/matches/{id}
    @Test void testGetMatchById() throws Exception {
        when(matchService.getMatch(testUserId, testMatchId)).thenReturn(createTestMatch("NEW"));
        mockMvc.perform(get("/api/matches/{id}", testMatchId).session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.matchId").value(testMatchId))
                .andExpect(jsonPath("$.matchReason").value("Exact UPC match: UPC 840059614922 is listed on this recall."));
    }

    @Test void testGetMatchNotFoundOrOtherUsers() throws Exception {
        when(matchService.getMatch(testUserId, 99)).thenReturn(null);
        mockMvc.perform(get("/api/matches/{id}", 99).session(session)).andExpect(status().isNotFound());
    }

    @Test void testInvalidMatchId() throws Exception {
        mockMvc.perform(get("/api/matches/abc").session(session)).andExpect(status().isBadRequest());
        verifyNoInteractions(matchService);
    }

    // PATCH /api/matches/{id}/status
    @Test void testUpdateStatus() throws Exception {
        when(matchService.updateStatus(testUserId, testMatchId, "VIEWED")).thenReturn(createTestMatch("VIEWED"));
        mockMvc.perform(json(patch("/api/matches/{id}/status", testMatchId).session(session), "{\"status\":\"VIEWED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VIEWED"));
        verify(matchService).updateStatus(testUserId, testMatchId, "VIEWED");
    }

    @Test void testUpdateStatusInvalidTransition() throws Exception {
        when(matchService.updateStatus(testUserId, testMatchId, "NEW")).thenThrow(new IllegalStateException("A DISMISSED match cannot be changed to NEW."));
        mockMvc.perform(json(patch("/api/matches/{id}/status", testMatchId).session(session), "{\"status\":\"NEW\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A DISMISSED match cannot be changed to NEW."));
    }

    @Test void testUpdateStatusInvalidValue() throws Exception {
        when(matchService.updateStatus(testUserId, testMatchId, "OPEN")).thenThrow(new IllegalArgumentException("status must be NEW, VIEWED or DISMISSED."));
        mockMvc.perform(json(patch("/api/matches/{id}/status", testMatchId).session(session), "{\"status\":\"OPEN\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test void testUpdateStatusWithNonStringValue() throws Exception {
        mockMvc.perform(json(patch("/api/matches/{id}/status", testMatchId).session(session), "{\"status\":3}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(matchService);
    }

    @Test void testUpdateStatusNotFoundOrOtherUsers() throws Exception {
        when(matchService.updateStatus(testUserId, 99, "DISMISSED")).thenReturn(null);
        mockMvc.perform(json(patch("/api/matches/{id}/status", 99).session(session), "{\"status\":\"DISMISSED\"}"))
                .andExpect(status().isNotFound());
    }

    @Test void testUpdateStatusUsesSessionUserId() throws Exception {
        when(matchService.updateStatus(testUserId, testMatchId, "VIEWED")).thenReturn(createTestMatch("VIEWED"));
        mockMvc.perform(json(patch("/api/matches/{id}/status", testMatchId).session(session), "{\"status\":\"VIEWED\",\"userId\":999}"))
                .andExpect(status().isOk());
        verify(matchService).updateStatus(testUserId, testMatchId, "VIEWED");
        verifyNoMoreInteractions(matchService);
    }
}
