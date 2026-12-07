package com.dbfinalproject.repository;

import com.dbfinalproject.service.RecallMatcher.MatchResult;
import com.dbfinalproject.service.RecallMatcher.ProductInfo;
import com.dbfinalproject.service.RecallMatcher.RecallCandidate;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Repository
public class MatchRepository {

    // Separator used when GROUP_CONCAT combines child rows into one column.
    // Must match the separator written in the SQL below.
    private static final String SEPARATOR = " ||| ";

    private final DataSource dataSource;

    // Constructor
    public MatchRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Result of saving one product's matches.
     *
     * @param saved    false if the product was deleted or edited during the check
     * @param inserted number of new matches added
     * @param deleted  number of outdated matches removed
     */
    public record SaveResult(boolean saved, int inserted, int deleted) {
    }

    // Candidate lookup

    /**
     * Retrieves every product owned by a user, including receipt-confirmed products.
     */
    public List<ProductInfo> findProductsForUser(int userId) throws SQLException {

        // Query: Retrieves the products a recall check compares against the catalog
        String sql =
        """
        select user_product_id, product_name, brand, model_number, upc
        from User_Products
        where user_id = ?
        order by user_product_id;
        """;

        List<ProductInfo> products = new ArrayList<>();

        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, userId);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    products.add(new ProductInfo(
                        resultSet.getInt("user_product_id"),
                        resultSet.getString("product_name"),
                        resultSet.getString("brand"),
                        resultSet.getString("model_number"),
                        resultSet.getString("upc")));
                }
            }
        }

        return products;
    }

    /**
     * Finds recalls that list an exact UPC. UPCs are compared as strings so
     * leading zeros are preserved. This is the query optimized by the
     * Recall_UPCs(upc) index.
     */
    public List<Integer> findRecallIdsByUpc(String upc) throws SQLException {

        // Query: Exact UPC lookup
        String sql =
        """
        select distinct recall_id
        from Recall_UPCs
        where upc = ?
        order by recall_id;
        """;

        List<Integer> recallIds = new ArrayList<>();

        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, upc);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    recallIds.add(resultSet.getInt("recall_id"));
                }
            }
        }

        return recallIds;
    }

    /**
     * Retrieves candidate recalls for one product. Candidates are the recalls
     * found by UPC, plus (with a brand) recalls whose title, recalled product
     * names, manufacturer names or description contain the brand word, or
     * (without a brand) recalls containing every name keyword or the model
     * number in their title, description or recalled product names. Each
     * candidate's product names, manufacturer names and UPCs are combined with
     * GROUP_CONCAT so the matching rules can be applied in Java.
     *
     * @param recallIds    recall IDs found by exact UPC (may be empty)
     * @param brandTerm    a lowercase letters-and-digits brand word, or null
     * @param keywordTerms lowercase letters-and-digits name keywords, used when there is no brand (may be empty)
     * @param modelTerm    model number parts joined by % (for example ZK%100), used when there is no brand, or null
     */
    public List<RecallCandidate> findCandidates(List<Integer> recallIds, String brandTerm,
        List<String> keywordTerms, String modelTerm) throws SQLException {

        boolean hasIds = recallIds != null && !recallIds.isEmpty();
        boolean hasBrand = brandTerm != null && !brandTerm.isBlank();
        boolean hasKeywords = keywordTerms != null && !keywordTerms.isEmpty();
        boolean hasModel = modelTerm != null && !modelTerm.isBlank();

        if (!hasIds && !hasBrand && !hasKeywords && !hasModel) {
            return List.of();
        }

        // Query: Candidate recalls with their product names, manufacturers and UPCs
        StringBuilder sql = new StringBuilder(
        """
        select r.recall_id, r.title, r.description,
            (select group_concat(rp.product_name order by rp.recall_product_id separator ' ||| ')
             from Recall_Products rp
             where rp.recall_id = r.recall_id) as product_names,
            (select group_concat(m.manufacturer_name order by m.manufacturer_name separator ' ||| ')
             from Recall_Manufacturers rm
             join Manufacturers m on m.manufacturer_id = rm.manufacturer_id
             where rm.recall_id = r.recall_id) as manufacturer_names,
            (select group_concat(u.upc order by u.upc separator ' ||| ')
             from Recall_UPCs u
             where u.recall_id = r.recall_id) as upcs
        from Recalls r
        where
        """);

        // Search terms contain only letters and digits (the model term may also
        // contain %), so user input never adds its own LIKE wildcards
        String textCondition =
            """
            (r.title like ? or r.description like ?
                or exists (select 1 from Recall_Products rp
                    where rp.recall_id = r.recall_id and rp.product_name like ?))""";

        List<String> conditions = new ArrayList<>();
        List<String> patterns = new ArrayList<>();

        if (hasIds) {
            conditions.add("r.recall_id in (" + String.join(", ", Collections.nCopies(recallIds.size(), "?")) + ")");
        }

        if (hasBrand) {
            conditions.add(textCondition);
            conditions.add(
                """
                exists (select 1 from Recall_Manufacturers rm
                    join Manufacturers m on m.manufacturer_id = rm.manufacturer_id
                    where rm.recall_id = r.recall_id and m.manufacturer_name like ?)""");
            String pattern = "%" + brandTerm.strip() + "%";
            patterns.addAll(List.of(pattern, pattern, pattern, pattern));
        }

        if (hasKeywords) {
            // Every keyword must appear somewhere in the recall
            conditions.add("(" + String.join("\n    and ", Collections.nCopies(keywordTerms.size(), textCondition)) + ")");
            for (String term : keywordTerms) {
                String pattern = "%" + term.strip() + "%";
                patterns.addAll(List.of(pattern, pattern, pattern));
            }
        }

        if (hasModel) {
            conditions.add("(r.title like ? or r.description like ?)");
            String pattern = "%" + modelTerm.strip() + "%";
            patterns.addAll(List.of(pattern, pattern));
        }

        sql.append(String.join("\nor ", conditions));
        sql.append("\norder by r.recall_date desc, r.recall_id desc;");

        List<RecallCandidate> candidates = new ArrayList<>();

        try (Connection connection = dataSource.getConnection()) {

            allowLongGroupConcat(connection);

            try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {

                int parameterIndex = 1;

                if (hasIds) {
                    for (Integer recallId : recallIds) {
                        statement.setInt(parameterIndex++, recallId);
                    }
                }

                for (String pattern : patterns) {
                    statement.setString(parameterIndex++, pattern);
                }

                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        candidates.add(new RecallCandidate(
                            resultSet.getInt("recall_id"),
                            resultSet.getString("title"),
                            resultSet.getString("description"),
                            splitList(resultSet.getString("product_names")),
                            splitList(resultSet.getString("manufacturer_names")),
                            splitList(resultSet.getString("upcs"))));
                    }
                }
            }
        }

        return candidates;
    }

    // Saving results

    /**
     * Saves the matches found for one product in a single transaction.
     *
     * The product row is locked first (the same lock the inventory update
     * uses) and compared with the values that were matched, so a product edited
     * or deleted during the check never receives outdated matches. Existing
     * matches that are still valid keep their status and timestamp, new ones
     * are inserted once, and matches that no longer apply are deleted.
     */
    public SaveResult saveMatchesForProduct(int userId, ProductInfo evaluatedProduct, List<MatchResult> matches) throws SQLException {

        // Query: Locks the owned product while its matches are replaced
        String lockProductSql =
        """
        select product_name, brand, model_number, upc
        from User_Products
        where user_product_id = ?
        and user_id = ?
        for update;
        """;

        // Query: Retrieves the recalls this product is already matched with
        String existingSql =
        """
        select recall_id
        from Recall_Matches
        where user_product_id = ?;
        """;

        // Query: Deletes a match that no longer applies
        String deleteSql =
        """
        delete from Recall_Matches
        where user_product_id = ?
        and recall_id = ?;
        """;

        // Query: Inserts a new potential match (status defaults to NEW)
        String insertSql =
        """
        insert into Recall_Matches (user_product_id, recall_id, match_reason)
        values (?, ?, ?);
        """;

        int productId = evaluatedProduct.userProductId();

        // One result per recall
        Map<Integer, MatchResult> currentMatches = new LinkedHashMap<>();
        for (MatchResult match : matches) {
            currentMatches.putIfAbsent(match.recallId(), match);
        }

        try (Connection connection = dataSource.getConnection()) {

            connection.setAutoCommit(false);

            try {
                // Locks the product and confirms it still has the matched values
                try (PreparedStatement statement = connection.prepareStatement(lockProductSql)) {

                    statement.setInt(1, productId);
                    statement.setInt(2, userId);

                    try (ResultSet resultSet = statement.executeQuery()) {

                        if (!resultSet.next()
                            || !Objects.equals(resultSet.getString("product_name"), evaluatedProduct.productName())
                            || !Objects.equals(resultSet.getString("brand"), evaluatedProduct.brand())
                            || !Objects.equals(resultSet.getString("model_number"), evaluatedProduct.modelNumber())
                            || !Objects.equals(resultSet.getString("upc"), evaluatedProduct.upc())) {

                            connection.rollback();
                            return new SaveResult(false, 0, 0);
                        }
                    }
                }

                // Retrieves existing matches
                Set<Integer> existingRecallIds = new HashSet<>();

                try (PreparedStatement statement = connection.prepareStatement(existingSql)) {

                    statement.setInt(1, productId);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        while (resultSet.next()) {
                            existingRecallIds.add(resultSet.getInt("recall_id"));
                        }
                    }
                }

                // Deletes matches that no longer apply
                int deleted = 0;

                try (PreparedStatement statement = connection.prepareStatement(deleteSql)) {
                    for (Integer recallId : existingRecallIds) {
                        if (!currentMatches.containsKey(recallId)) {
                            statement.setInt(1, productId);
                            statement.setInt(2, recallId);
                            deleted += statement.executeUpdate();
                        }
                    }
                }

                // Inserts matches that do not exist yet
                int inserted = 0;

                try (PreparedStatement statement = connection.prepareStatement(insertSql)) {
                    for (MatchResult match : currentMatches.values()) {
                        if (!existingRecallIds.contains(match.recallId())) {
                            statement.setInt(1, productId);
                            statement.setInt(2, match.recallId());
                            statement.setString(3, match.reason());
                            inserted += statement.executeUpdate();
                        }
                    }
                }

                connection.commit();
                return new SaveResult(true, inserted, deleted);

            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    // Alerts

    // Query: Joins the user's products, their matches and the matched recalls,
    // with each recall's hazards and remedies (shared by the list and detail queries)
    private static final String MATCH_SELECT =
    """
    select m.match_id, m.user_product_id, up.product_name, up.brand, up.model_number, up.upc,
        m.recall_id, r.title, r.recall_date, r.official_url,
        (select group_concat(h.hazard_description order by h.hazard_id separator ' ||| ')
         from Recall_Hazards h
         where h.recall_id = r.recall_id) as hazards,
        (select group_concat(rr.remedy_description order by rr.remedy_id separator ' ||| ')
         from Recall_Remedies rr
         where rr.recall_id = r.recall_id) as remedies,
        m.match_reason, m.status, m.matched_at
    from Recall_Matches m
    join User_Products up on up.user_product_id = m.user_product_id
    join Recalls r on r.recall_id = m.recall_id
    where up.user_id = ?
    """;

    /**
     * Retrieves the user's matches, with optional status and product filters,
     * newest first.
     */
    public List<Map<String, Object>> findMatches(int userId, String status, Integer userProductId) throws SQLException {

        StringBuilder sql = new StringBuilder(MATCH_SELECT);

        if (status != null) {
            sql.append(" and m.status = ?");
        }

        if (userProductId != null) {
            sql.append(" and m.user_product_id = ?");
        }

        sql.append(" order by m.matched_at desc, m.match_id desc;");

        List<Map<String, Object>> matches = new ArrayList<>();

        try (Connection connection = dataSource.getConnection()) {

            allowLongGroupConcat(connection);

            try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {

                int parameterIndex = 1;
                statement.setInt(parameterIndex++, userId);

                if (status != null) {
                    statement.setString(parameterIndex++, status);
                }

                if (userProductId != null) {
                    statement.setInt(parameterIndex++, userProductId);
                }

                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        matches.add(mapMatch(resultSet));
                    }
                }
            }
        }

        return matches;
    }

    /**
     * Retrieves one match, only if the user owns its product.
     */
    public Map<String, Object> findMatchById(int userId, int matchId) throws SQLException {

        String sql = MATCH_SELECT + " and m.match_id = ?;";

        try (Connection connection = dataSource.getConnection()) {

            allowLongGroupConcat(connection);

            try (PreparedStatement statement = connection.prepareStatement(sql)) {

                statement.setInt(1, userId);
                statement.setInt(2, matchId);

                try (ResultSet resultSet = statement.executeQuery()) {
                    if (resultSet.next()) {
                        return mapMatch(resultSet);
                    }
                }
            }
        }

        return null;
    }

    /**
     * Changes a match's status in one statement, only if the user owns the
     * product and the match currently has one of the allowed statuses.
     *
     * @return true if a matching row was found and updated
     */
    public boolean updateStatus(int userId, int matchId, String newStatus, List<String> allowedCurrentStatuses) throws SQLException {

        // Query: Updates a match's status with an ownership check
        String sql =
            """
            update Recall_Matches m
            join User_Products up on up.user_product_id = m.user_product_id
            set m.status = ?
            where m.match_id = ?
            and up.user_id = ?
            and m.status in (""" + String.join(", ", Collections.nCopies(allowedCurrentStatuses.size(), "?")) + ");";

        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {

            int parameterIndex = 1;
            statement.setString(parameterIndex++, newStatus);
            statement.setInt(parameterIndex++, matchId);
            statement.setInt(parameterIndex++, userId);

            for (String status : allowedCurrentStatuses) {
                statement.setString(parameterIndex++, status);
            }

            return statement.executeUpdate() > 0;
        }
    }

    /**
     * Retrieves the user's products that match more than one distinct recall.
     */
    public List<Map<String, Object>> findMultipleNoticeProducts(int userId) throws SQLException {

        // Query: Owned products with more than one recall notice
        String sql =
        """
        select up.user_product_id, up.product_name, up.brand,
            count(distinct m.recall_id) as notice_count,
            sum(m.status = 'NEW') as new_count,
            max(r.recall_date) as latest_recall_date
        from User_Products up
        join Recall_Matches m on m.user_product_id = up.user_product_id
        join Recalls r on r.recall_id = m.recall_id
        where up.user_id = ?
        group by up.user_product_id, up.product_name, up.brand
        having count(distinct m.recall_id) > 1
        order by notice_count desc, up.product_name asc;
        """;

        List<Map<String, Object>> products = new ArrayList<>();

        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, userId);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    Map<String, Object> product = new LinkedHashMap<>();
                    product.put("userProductId", resultSet.getInt("user_product_id"));
                    product.put("productName", resultSet.getString("product_name"));
                    product.put("brand", resultSet.getString("brand"));
                    product.put("noticeCount", resultSet.getInt("notice_count"));
                    product.put("newCount", resultSet.getInt("new_count"));
                    product.put("latestRecallDate", toLocalDate(resultSet.getDate("latest_recall_date")));
                    products.add(product);
                }
            }
        }

        return products;
    }

    /**
     * Counts all of the user's matches, including dismissed ones.
     */
    public int countMatchesForUser(int userId) throws SQLException {

        // Query: Counts the user's saved matches
        String sql =
        """
        select count(*) as match_count
        from Recall_Matches m
        join User_Products up on up.user_product_id = m.user_product_id
        where up.user_id = ?;
        """;

        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, userId);

            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt("match_count");
            }
        }
    }

    // Helpers

    /**
     * Converts a joined match row into the API's match object.
     */
    private Map<String, Object> mapMatch(ResultSet resultSet) throws SQLException {

        Map<String, Object> match = new LinkedHashMap<>();

        match.put("matchId", resultSet.getInt("match_id"));
        match.put("userProductId", resultSet.getInt("user_product_id"));
        match.put("productName", resultSet.getString("product_name"));
        match.put("brand", resultSet.getString("brand"));
        match.put("modelNumber", resultSet.getString("model_number"));
        match.put("upc", resultSet.getString("upc"));
        match.put("recallId", resultSet.getInt("recall_id"));
        match.put("recallTitle", resultSet.getString("title"));
        match.put("recallDate", toLocalDate(resultSet.getDate("recall_date")));
        match.put("officialUrl", resultSet.getString("official_url"));
        match.put("hazards", splitList(resultSet.getString("hazards")));
        match.put("remedies", splitList(resultSet.getString("remedies")));
        match.put("matchReason", resultSet.getString("match_reason"));
        match.put("status", resultSet.getString("status"));
        match.put("matchedAt", resultSet.getTimestamp("matched_at").toLocalDateTime());

        return match;
    }

    /**
     * Splits a GROUP_CONCAT column back into a list ([] when empty).
     */
    private static List<String> splitList(String value) {
        List<String> values = new ArrayList<>();
        if (value == null || value.isEmpty()) {
            return values;
        }
        for (String part : value.split(java.util.regex.Pattern.quote(SEPARATOR))) {
            if (!part.isBlank()) {
                values.add(part);
            }
        }
        return values;
    }

    private static java.time.LocalDate toLocalDate(Date date) {
        return date == null ? null : date.toLocalDate();
    }

    /**
     * Raises GROUP_CONCAT's 1,024-character default for this connection so
     * long hazard, remedy and product lists are not cut off.
     */
    private static void allowLongGroupConcat(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("set session group_concat_max_len = 1000000");
        }
    }
}
