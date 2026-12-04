package com.dbfinalproject.repository;

import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class RecallRepository {
    private final DataSource dataSource;

    public RecallRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** Search the catalog. All supplied filters are combined with AND. */
    public List<Map<String, Object>> searchRecalls(
            String q, String manufacturer, String productType,
            LocalDate startDate, LocalDate endDate) throws SQLException {
        StringBuilder sql = new StringBuilder("""
                SELECT r.recall_id, r.recall_number, r.recall_date, r.title
                FROM Recalls r
                WHERE 1 = 1
                """);
        List<Object> parameters = new ArrayList<>();

        // EXISTS keeps the outer result at one row per recall, even when
        // multiple associated products or manufacturers match the keyword.
        if (hasText(q)) {
            sql.append("""
                    AND (r.title LIKE ? ESCAPE '!'
                         OR r.description LIKE ? ESCAPE '!'
                         OR EXISTS (
                             SELECT 1 FROM Recall_Products p
                             WHERE p.recall_id = r.recall_id
                               AND p.product_name LIKE ? ESCAPE '!'
                         )
                         OR EXISTS (
                             SELECT 1 FROM Recall_Manufacturers rm
                             JOIN Manufacturers m ON m.manufacturer_id = rm.manufacturer_id
                             WHERE rm.recall_id = r.recall_id
                               AND m.manufacturer_name LIKE ? ESCAPE '!'
                         ))
                    """);
            String pattern = containsPattern(q);
            for (int i = 0; i < 4; i++) {
                parameters.add(pattern);
            }
        }
        if (hasText(manufacturer)) {
            sql.append("""
                    AND EXISTS (
                        SELECT 1 FROM Recall_Manufacturers rm
                        JOIN Manufacturers m ON m.manufacturer_id = rm.manufacturer_id
                        WHERE rm.recall_id = r.recall_id
                          AND m.manufacturer_name LIKE ? ESCAPE '!'
                    )
                    """);
            parameters.add(containsPattern(manufacturer));
        }
        if (hasText(productType)) {
            sql.append("""
                    AND EXISTS (
                        SELECT 1 FROM Recall_Products p
                        WHERE p.recall_id = r.recall_id AND p.product_type = ?
                    )
                    """);
            parameters.add(productType.trim());
        }
        if (startDate != null) {
            sql.append(" AND r.recall_date >= ?\n");
            parameters.add(startDate);
        }
        if (endDate != null) {
            sql.append(" AND r.recall_date <= ?\n");
            parameters.add(endDate);
        }
        sql.append(" ORDER BY r.recall_date DESC, r.recall_id DESC");

        List<Map<String, Object>> recalls = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < parameters.size(); i++) {
                Object value = parameters.get(i);
                if (value instanceof LocalDate date) {
                    statement.setDate(i + 1, java.sql.Date.valueOf(date));
                } else {
                    statement.setString(i + 1, (String) value);
                }
            }
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    recalls.add(mapSummary(rows));
                }
            }
        }
        return recalls;
    }

    /** Retrieve the parent record and all five child collections. */
    public Optional<Map<String, Object>> findRecallById(int recallId) throws SQLException {
        String sql = """
                SELECT recall_id, recall_number, recall_date, title,
                       description, official_url, consumer_contact
                FROM Recalls WHERE recall_id = ?
                """;
        // The catalog is read-only during normal application operation.
        // Reuse one connection and close the parent result before child queries.
        try (Connection connection = dataSource.getConnection()) {
            Map<String, Object> recall;
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setInt(1, recallId);
                try (ResultSet rows = statement.executeQuery()) {
                    if (!rows.next()) {
                        return Optional.empty();
                    }
                    recall = mapSummary(rows);
                    recall.put("description", rows.getString("description"));
                    recall.put("officialUrl", rows.getString("official_url"));
                    recall.put("consumerContact", rows.getString("consumer_contact"));
                }
            }
            recall.put("products", findProducts(connection, recallId));
            recall.put("manufacturers", findManufacturers(connection, recallId));
            recall.put("hazards", findHazards(connection, recallId));
            recall.put("remedies", findRemedies(connection, recallId));
            recall.put("upcs", findUpcs(connection, recallId));
            return Optional.of(recall);
        }
    }

    private List<Map<String, Object>> findProducts(Connection connection, int recallId)
            throws SQLException {
        return queryChildren(connection, recallId, """
                SELECT recall_product_id, product_name, description,
                       product_type, category_id, number_of_units
                FROM Recall_Products WHERE recall_id = ?
                ORDER BY recall_product_id
                """, row -> {
            Map<String, Object> product = new LinkedHashMap<>();
            product.put("recallProductId", row.getInt("recall_product_id"));
            product.put("productName", row.getString("product_name"));
            product.put("description", row.getString("description"));
            product.put("productType", row.getString("product_type"));
            product.put("categoryId", row.getString("category_id"));
            product.put("numberOfUnits", row.getString("number_of_units"));
            return product;
        });
    }

    private List<Map<String, Object>> findManufacturers(Connection connection, int recallId)
            throws SQLException {
        return queryChildren(connection, recallId, """
                SELECT m.manufacturer_id, m.manufacturer_name
                FROM Recall_Manufacturers rm
                JOIN Manufacturers m ON m.manufacturer_id = rm.manufacturer_id
                WHERE rm.recall_id = ?
                ORDER BY m.manufacturer_name, m.manufacturer_id
                """, row -> Map.of(
                "manufacturerId", row.getInt("manufacturer_id"),
                "manufacturerName", row.getString("manufacturer_name")));
    }

    private List<Map<String, Object>> findHazards(Connection connection, int recallId)
            throws SQLException {
        return queryChildren(connection, recallId, """
                SELECT hazard_id, hazard_description
                FROM Recall_Hazards WHERE recall_id = ? ORDER BY hazard_id
                """, row -> Map.of(
                "hazardId", row.getInt("hazard_id"),
                "hazardDescription", row.getString("hazard_description")));
    }

    private List<Map<String, Object>> findRemedies(Connection connection, int recallId)
            throws SQLException {
        return queryChildren(connection, recallId, """
                SELECT remedy_id, remedy_description
                FROM Recall_Remedies WHERE recall_id = ? ORDER BY remedy_id
                """, row -> Map.of(
                "remedyId", row.getInt("remedy_id"),
                "remedyDescription", row.getString("remedy_description")));
    }

    private List<String> findUpcs(Connection connection, int recallId) throws SQLException {
        return queryChildren(connection, recallId, """
                SELECT upc FROM Recall_UPCs WHERE recall_id = ? ORDER BY upc
                """, row -> row.getString("upc"));
    }

    // Reusable JDBC loop. SQL is supplied only by fixed private queries above.
    private <T> List<T> queryChildren(Connection connection, int recallId,
                                      String sql, RowMapper<T> mapper) throws SQLException {
        List<T> results = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, recallId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    results.add(mapper.map(rows));
                }
            }
        }
        return results;
    }

    @FunctionalInterface
    private interface RowMapper<T> {
        T map(ResultSet row) throws SQLException;
    }

    private Map<String, Object> mapSummary(ResultSet row) throws SQLException {
        // Mutable map allows SQL NULL values to become JSON null.
        Map<String, Object> recall = new LinkedHashMap<>();
        recall.put("recallId", row.getInt("recall_id"));
        recall.put("recallNumber", row.getString("recall_number"));
        recall.put("recallDate", row.getString("recall_date"));
        recall.put("title", row.getString("title"));
        return recall;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    // Treat %, _ and ! typed by users as literal characters, not LIKE syntax.
    private static String containsPattern(String value) {
        return "%" + value.trim().replace("!", "!!")
                .replace("%", "!%").replace("_", "!_") + "%";
    }
}
