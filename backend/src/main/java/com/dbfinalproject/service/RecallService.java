package com.dbfinalproject.service;

import com.dbfinalproject.repository.RecallRepository;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class RecallService {
    private final RecallRepository recallRepository;

    public RecallService(RecallRepository recallRepository) {
        this.recallRepository = recallRepository;
    }

    /** Validate optional search filters before executing SQL. */
    public List<Map<String, Object>> searchRecalls(
            String q, String manufacturer, String productType,
            String startDate, String endDate) throws SQLException {
        LocalDate start = parseDate(startDate, "startDate");
        LocalDate end = parseDate(endDate, "endDate");
        if (start != null && end != null && start.isAfter(end)) {
            throw new IllegalArgumentException("startDate must be on or before endDate.");
        }
        return recallRepository.searchRecalls(
                normalize(q), normalize(manufacturer), normalize(productType), start, end);
    }

    /** Invalid IDs are rejected; valid but absent IDs return Optional.empty(). */
    public Optional<Map<String, Object>> findRecallById(int recallId) throws SQLException {
        if (recallId <= 0) {
            throw new IllegalArgumentException("Recall ID must be a positive integer.");
        }
        return recallRepository.findRecallById(recallId);
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static LocalDate parseDate(String value, String field) {
        String normalized = normalize(value);
        if (normalized == null) {
            return null;
        }
        String message = field + " must be a valid date in YYYY-MM-DD format (years 1000-9999).";
        if (!normalized.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            throw new IllegalArgumentException(message);
        }
        try {
            LocalDate date = LocalDate.parse(normalized);
            if (date.getYear() < 1000) {
                throw new IllegalArgumentException(message);
            }
            return date;
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(message, ex);
        }
    }
}
