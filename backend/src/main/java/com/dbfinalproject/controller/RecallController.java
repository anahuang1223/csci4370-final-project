package com.dbfinalproject.controller;

import com.dbfinalproject.exception.ApiException;
import com.dbfinalproject.security.SessionAuthHelper;
import com.dbfinalproject.service.RecallService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/recalls")
public class RecallController {
    private final RecallService recallService;
    private final SessionAuthHelper sessionAuthHelper;

    public RecallController(RecallService recallService, SessionAuthHelper sessionAuthHelper) {
        this.recallService = recallService;
        this.sessionAuthHelper = sessionAuthHelper;
    }

    @GetMapping
    public List<Map<String, Object>> searchRecalls(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "manufacturer", required = false) String manufacturer,
            @RequestParam(name = "productType", required = false) String productType,
            @RequestParam(name = "startDate", required = false) String startDate,
            @RequestParam(name = "endDate", required = false) String endDate,
            HttpServletRequest request) throws SQLException {
        sessionAuthHelper.requireCurrentUserId(request);
        try {
            return recallService.searchRecalls(q, manufacturer, productType, startDate, endDate);
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }

    @GetMapping("/{id}")
    public Map<String, Object> getRecall(@PathVariable("id") String id,
                                        HttpServletRequest request) throws SQLException {
        sessionAuthHelper.requireCurrentUserId(request);
        int recallId;
        try {
            recallId = Integer.parseInt(id);
        } catch (NumberFormatException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Recall ID must be a positive integer.");
        }
        try {
            return recallService.findRecallById(recallId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Recall not found."));
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }
}
