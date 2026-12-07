package com.dbfinalproject.service;

import com.dbfinalproject.repository.MatchRepository;
import com.dbfinalproject.service.RecallMatcher.MatchResult;
import com.dbfinalproject.service.RecallMatcher.ProductInfo;
import com.dbfinalproject.service.RecallMatcher.RecallCandidate;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class MatchService {

    public static final List<String> STATUSES = List.of("NEW", "VIEWED", "DISMISSED");

    private final MatchRepository matchRepository;
    private final RecallMatcher recallMatcher = new RecallMatcher();

    // Constructor
    public MatchService(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    /**
     * Checks every product the user owns against the recall catalog, saves
     * new matches, keeps still-valid matches (with their status and
     * timestamp) and removes matches that no longer apply.
     *
     * @return checkedProducts, newMatches and totalMatches
     */
    public Map<String, Object> checkForRecalls(int userId) throws SQLException {

        List<ProductInfo> products = matchRepository.findProductsForUser(userId);

        int newMatches = 0;

        for (ProductInfo product : products) {
            List<MatchResult> matches = findMatchesForProduct(product);
            newMatches += matchRepository.saveMatchesForProduct(userId, product, matches).inserted();
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("checkedProducts", products.size());
        summary.put("newMatches", newMatches);
        summary.put("totalMatches", matchRepository.countMatchesForUser(userId));

        return summary;
    }

    /**
     * Finds the potential recall matches for one product. Products without a
     * brand are searched by their name keywords and model number; products with
     * nothing specific enough to search for are never matched.
     */
    public List<MatchResult> findMatchesForProduct(ProductInfo product) throws SQLException {

        // Narrows the catalog with SQL: exact UPC hits, then recalls mentioning
        // the brand, or (without a brand) the name keywords or model number
        String upc = RecallMatcher.normalizeUpc(product.upc());
        List<Integer> upcRecallIds = upc.isEmpty() ? List.of() : matchRepository.findRecallIdsByUpc(upc);
        String brandTerm = RecallMatcher.brandSearchTerm(product.brand());
        List<String> keywordTerms = brandTerm == null ? RecallMatcher.keywordSearchTerms(product.productName()) : List.of();
        String modelTerm = brandTerm == null ? RecallMatcher.modelSearchTerm(product.modelNumber()) : null;

        if (upcRecallIds.isEmpty() && brandTerm == null && keywordTerms.isEmpty() && modelTerm == null) {
            return List.of();
        }

        // Applies the matching rules to each candidate
        List<MatchResult> results = new ArrayList<>();

        for (RecallCandidate candidate : matchRepository.findCandidates(upcRecallIds, brandTerm, keywordTerms, modelTerm)) {
            recallMatcher.evaluate(product, candidate).ifPresent(results::add);
        }

        return results;
    }

    /**
     * Retrieves the user's matches with optional status and product filters.
     *
     * @throws IllegalArgumentException if a filter is invalid
     */
    public List<Map<String, Object>> getMatches(int userId, String status, Integer userProductId) throws SQLException {

        String normalizedStatus = normalizeStatus(status, false);

        if (userProductId != null && userProductId <= 0) {
            throw new IllegalArgumentException("userProductId must be a positive number.");
        }

        return matchRepository.findMatches(userId, normalizedStatus, userProductId);
    }

    /**
     * Retrieves one of the user's matches, or null if it does not exist or
     * belongs to another user.
     */
    public Map<String, Object> getMatch(int userId, int matchId) throws SQLException {
        return matchRepository.findMatchById(userId, matchId);
    }

    /**
     * Changes a match's status. NEW may become VIEWED or DISMISSED, VIEWED may
     * become DISMISSED, and repeating the current status is allowed.
     *
     * @return the updated match, or null if it does not exist or belongs to another user
     * @throws IllegalArgumentException if the status is missing or unknown
     * @throws IllegalStateException if the change is not an allowed transition
     */
    public Map<String, Object> updateStatus(int userId, int matchId, String status) throws SQLException {

        String newStatus = normalizeStatus(status, true);

        boolean updated = matchRepository.updateStatus(userId, matchId, newStatus, allowedCurrentStatuses(newStatus));

        Map<String, Object> match = matchRepository.findMatchById(userId, matchId);

        if (match == null) {
            return null;
        }

        if (!updated && !newStatus.equals(match.get("status"))) {
            throw new IllegalStateException("A " + match.get("status") + " match cannot be changed to " + newStatus + ".");
        }

        return match;
    }

    /**
     * Retrieves the user's products that match more than one recall.
     */
    public List<Map<String, Object>> getMultipleNoticeProducts(int userId) throws SQLException {
        return matchRepository.findMultipleNoticeProducts(userId);
    }

    /**
     * The statuses a match may currently have to be changed to the new status.
     */
    public static List<String> allowedCurrentStatuses(String newStatus) {
        return switch (newStatus) {
            case "NEW" -> List.of("NEW");
            case "VIEWED" -> List.of("NEW", "VIEWED");
            case "DISMISSED" -> List.of("NEW", "VIEWED", "DISMISSED");
            default -> throw new IllegalArgumentException("status must be NEW, VIEWED or DISMISSED.");
        };
    }

    /**
     * Validates a status, accepting any letter case.
     */
    private String normalizeStatus(String status, boolean required) {

        if (status == null || status.isBlank()) {
            if (required) {
                throw new IllegalArgumentException("status is required.");
            }
            return null;
        }

        String normalized = status.strip().toUpperCase(Locale.ROOT);

        if (!STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("status must be NEW, VIEWED or DISMISSED.");
        }

        return normalized;
    }
}
