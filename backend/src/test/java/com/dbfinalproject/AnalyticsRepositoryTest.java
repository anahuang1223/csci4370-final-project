package com.dbfinalproject;

import com.dbfinalproject.repository.AnalyticsRepository;
import com.dbfinalproject.repository.ProductRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
public class AnalyticsRepositoryTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private AnalyticsRepository analyticsRepository;

    @Autowired
    private ProductRepository productRepository;

    private Integer testUserId;
    private Integer otherUserId;
    private final List<Integer> testRecallIds = new ArrayList<>();

    @BeforeEach
    public void setUp() throws SQLException {
        testUserId = createTestUser("Analytics Test User");
        otherUserId = createTestUser("Other Analytics User");
    }

    @AfterEach
    public void cleanUp() throws SQLException {
        // Deleting users also removes their products and matches.
        execute("delete from Users where user_id in (?, ?);", testUserId, otherUserId);
        for (int recallId : testRecallIds) {
            execute("delete from Recalls where recall_id = ?;", recallId);
        }
    }

    private void bind(PreparedStatement statement, Object... args) throws SQLException {
        for (int i = 0; i < args.length; i++) {
            statement.setObject(i + 1, args[i]);
        }
    }

    private void execute(String sql, Object... args) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, args);
            statement.executeUpdate();
        }
    }

    private int createTestUser(String username) throws SQLException {
        String sql = "insert into Users (email, password, username) values (?, ?, ?);";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, UUID.randomUUID() + "@example.com", "TEST_ONLY_NOT_A_REAL_PASSWORD", username);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
        }
        throw new SQLException("Failed to retrieve test user ID.");
    }

    private int createTestProduct(int userId, String productName, String brand) throws SQLException {
        return productRepository.createProduct(userId, productName, brand, null, null);
    }

    private int createTestRecall() throws SQLException {
        // Negative IDs avoid ordinary positive CPSC recall IDs.
        int recallId = -ThreadLocalRandom.current().nextInt(1, Integer.MAX_VALUE);
        execute("insert into Recalls (recall_id, title) values (?, ?);", recallId, "Temporary Analytics Test Recall");
        testRecallIds.add(recallId);
        return recallId;
    }

    private void createTestMatch(int productId, int recallId, String status) throws SQLException {
        execute("insert into Recall_Matches (user_product_id, recall_id, match_reason, status) values (?, ?, ?, ?);",
                productId, recallId, "Temporary test match", status);
    }

    private Map<String, Object> brandCount(String brand, int count) {
        return Map.of("brand", brand, "count", count);
    }

    @Test
    public void testGetTotalProducts() throws SQLException {
        createTestProduct(testUserId, "Laptop", "Dell");
        createTestProduct(testUserId, "Monitor", "Dell");
        createTestProduct(testUserId, "Phone", "Samsung");
        assertEquals(3, analyticsRepository.getTotalProducts(testUserId));
    }

    @Test
    public void testGetMatchedProducts() throws SQLException {
        int laptopId = createTestProduct(testUserId, "Laptop", "Dell");
        int phoneId = createTestProduct(testUserId, "Phone", "Samsung");
        createTestProduct(testUserId, "Monitor", "Dell");

        // Two matches for the laptop must count as only one matched product.
        createTestMatch(laptopId, createTestRecall(), "NEW");
        createTestMatch(laptopId, createTestRecall(), "VIEWED");
        createTestMatch(phoneId, createTestRecall(), "NEW");
        assertEquals(2, analyticsRepository.getMatchedProducts(testUserId));
    }

    @Test
    public void testGetTotalMatches() throws SQLException {
        int productId = createTestProduct(testUserId, "Laptop", "Dell");
        createTestMatch(productId, createTestRecall(), "NEW");
        createTestMatch(productId, createTestRecall(), "VIEWED");
        createTestMatch(productId, createTestRecall(), "DISMISSED");
        assertEquals(3, analyticsRepository.getTotalMatches(testUserId));
    }

    @Test
    public void testGetNewAlerts() throws SQLException {
        int productId = createTestProduct(testUserId, "Laptop", "Dell");
        createTestMatch(productId, createTestRecall(), "NEW");
        createTestMatch(productId, createTestRecall(), "NEW");
        createTestMatch(productId, createTestRecall(), "VIEWED");
        createTestMatch(productId, createTestRecall(), "DISMISSED");
        assertEquals(2, analyticsRepository.getNewAlerts(testUserId));
    }

    @Test
    public void testGetProductsByBrand() throws SQLException {
        createTestProduct(testUserId, "Laptop", "Dell");
        createTestProduct(testUserId, "Monitor", "Dell");
        createTestProduct(testUserId, "Phone", "Samsung");
        List<Map<String, Object>> brands = analyticsRepository.getProductsByBrand(testUserId);
        assertEquals(List.of(brandCount("Dell", 2), brandCount("Samsung", 1)), brands);
    }

    @Test
    public void testMissingBrands() throws SQLException {
        createTestProduct(testUserId, "Keyboard", null);
        createTestProduct(testUserId, "Mouse", null);
        createTestProduct(testUserId, "Laptop", "Dell");
        assertEquals(List.of(brandCount("Unknown", 2), brandCount("Dell", 1)), analyticsRepository.getProductsByBrand(testUserId));
    }

    @Test
    public void testBrandOrdering() throws SQLException {
        createTestProduct(testUserId, "Phone", "Samsung");
        createTestProduct(testUserId, "Laptop", "Dell");
        createTestProduct(testUserId, "Monitor", "Samsung");
        createTestProduct(testUserId, "Tablet", "Acer");
        assertEquals(List.of(brandCount("Samsung", 2), brandCount("Acer", 1), brandCount("Dell", 1)), analyticsRepository.getProductsByBrand(testUserId));
    }

    @Test
    public void testEmptyInventory() throws SQLException {
        assertEquals(0, analyticsRepository.getTotalProducts(testUserId));
        assertEquals(0, analyticsRepository.getMatchedProducts(testUserId));
        assertEquals(0, analyticsRepository.getTotalMatches(testUserId));
        assertEquals(0, analyticsRepository.getNewAlerts(testUserId));
        assertTrue(analyticsRepository.getProductsByBrand(testUserId).isEmpty());
    }

    @Test
    public void testUserIsolation() throws SQLException {
        int productId = createTestProduct(testUserId, "Laptop", "Dell");
        int otherProductId = createTestProduct(otherUserId, "Phone", "Samsung");
        createTestProduct(otherUserId, "Monitor", "Dell");
        int recallId = createTestRecall();
        createTestMatch(productId, recallId, "NEW");
        createTestMatch(otherProductId, recallId, "NEW");
        createTestMatch(otherProductId, createTestRecall(), "NEW");
        assertEquals(1, analyticsRepository.getTotalProducts(testUserId));
        assertEquals(1, analyticsRepository.getMatchedProducts(testUserId));
        assertEquals(1, analyticsRepository.getTotalMatches(testUserId));
        assertEquals(1, analyticsRepository.getNewAlerts(testUserId));
        assertEquals(List.of(brandCount("Dell", 1)),
                analyticsRepository.getProductsByBrand(testUserId));
        assertEquals(2, analyticsRepository.getTotalProducts(otherUserId));
        assertEquals(1, analyticsRepository.getMatchedProducts(otherUserId));
        assertEquals(2, analyticsRepository.getTotalMatches(otherUserId));
        assertEquals(2, analyticsRepository.getNewAlerts(otherUserId));
        assertEquals(List.of(brandCount("Dell", 1), brandCount("Samsung", 1)), analyticsRepository.getProductsByBrand(otherUserId));
    }

    @Test
    public void testDismissedMatches() throws SQLException {
        int productId = createTestProduct(testUserId, "Laptop", "Dell");
        createTestMatch(productId, createTestRecall(), "DISMISSED");
        assertEquals(1, analyticsRepository.getMatchedProducts(testUserId));
        assertEquals(1, analyticsRepository.getTotalMatches(testUserId));
        assertEquals(0, analyticsRepository.getNewAlerts(testUserId));
    }
}
