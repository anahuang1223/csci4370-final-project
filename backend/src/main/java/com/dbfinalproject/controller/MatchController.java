package com.dbfinalproject.controller;

import com.dbfinalproject.exception.ApiException;
import com.dbfinalproject.security.SessionAuthHelper;
import com.dbfinalproject.service.MatchService;
import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchService matchService;
    private final SessionAuthHelper sessionAuthHelper;

    // Constructor
    public MatchController(MatchService matchService, SessionAuthHelper sessionAuthHelper) {
        this.matchService = matchService;
        this.sessionAuthHelper = sessionAuthHelper;
    }

    /**
     * Checks all of the current user's products for potential recalls.
     */
    @PostMapping("/check")
    public Map<String, Object> checkForRecalls(HttpServletRequest request) throws SQLException {

        // Retrieves the current user's ID
        int userId = sessionAuthHelper.requireCurrentUserId(request);

        return matchService.checkForRecalls(userId);
    }

    /**
     * Retrieves the current user's matches, with optional status and product filters.
     */
    @GetMapping
    public List<Map<String, Object>> getMatches(HttpServletRequest request,
        @RequestParam(value = "status", required = false) String status,
        @RequestParam(value = "userProductId", required = false) Integer userProductId) throws SQLException {

        // Retrieves the current user's ID
        int userId = sessionAuthHelper.requireCurrentUserId(request);

        try {
            return matchService.getMatches(userId, status, userProductId);
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    /**
     * Retrieves the current user's products that match more than one recall.
     */
    @GetMapping("/multiple-notices")
    public List<Map<String, Object>> getMultipleNoticeProducts(HttpServletRequest request) throws SQLException {

        // Retrieves the current user's ID
        int userId = sessionAuthHelper.requireCurrentUserId(request);

        return matchService.getMultipleNoticeProducts(userId);
    }

    /**
     * Retrieves one of the current user's matches.
     */
    @GetMapping("/{id}")
    public Map<String, Object> getMatch(HttpServletRequest request, @PathVariable("id") int matchId) throws SQLException {

        // Retrieves the current user's ID
        int userId = sessionAuthHelper.requireCurrentUserId(request);

        Map<String, Object> match = matchService.getMatch(userId, matchId);

        // Rejects matches that do not exist or belong to another user
        if (match == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found.");
        }

        return match;
    }

    /**
     * Marks one of the current user's matches as NEW, VIEWED or DISMISSED.
     */
    @PatchMapping("/{id}/status")
    public Map<String, Object> updateStatus(HttpServletRequest request, @PathVariable("id") int matchId,
        @RequestBody Map<String, Object> requestBody) throws SQLException {

        // Retrieves the current user's ID
        int userId = sessionAuthHelper.requireCurrentUserId(request);

        // Rejects a status that isn't a string
        Object status = requestBody.get("status");
        if (status != null && !(status instanceof String)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "status must be a string.");
        }

        Map<String, Object> match;

        try {
            match = matchService.updateStatus(userId, matchId, (String) status);
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (IllegalStateException e) {
            throw new ApiException(HttpStatus.CONFLICT, e.getMessage());
        }

        // Rejects matches that do not exist or belong to another user
        if (match == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found.");
        }

        return match;
    }
}
