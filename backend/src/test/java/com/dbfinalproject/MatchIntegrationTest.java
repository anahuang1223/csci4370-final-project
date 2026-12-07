package com.dbfinalproject;

import com.dbfinalproject.repository.MatchRepository;
import com.dbfinalproject.repository.ProductRepository;
import com.dbfinalproject.service.MatchService;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Runs the full recall check against the local MySQL database.
 *
 * Uses two temporary recalls with negative IDs and the made-up brand
 * "Zorblax", so results never depend on (or change) the real CPSC catalog.
 * Everything created here is deleted after each test.
 */
@SpringBootTest
class MatchIntegrationTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private MatchService matchService;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private ProductRepository productRepository;

    private int testUserId;
    private int otherUserId;
    private int modelRecallId;   // lists a UPC and model numbers
    private int plainRecallId;   // lists neither

    // ---- Helpers ----

    private void bind(PreparedStatement statement, Object... args) throws SQLException {
        for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
    }

    private int insert(String sql, Object... args) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, args);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
            throw new SQLException("Failed to generate test ID.");
        }
    }

    private int execute(String sql, Object... args) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, args);
            return statement.executeUpdate();
        }
    }

    private int createTestUser(String username) throws SQLException {
        return insert("insert into Users (email, password, username) values (?, ?, ?);",
                UUID.randomUUID() + "@example.com", "TEST_ONLY_NOT_A_REAL_PASSWORD", username);
    }

    private int createTestRecall(String date, String title, String description, String productName) throws SQLException {
        int recallId;
        do {
            recallId = -ThreadLocalRandom.current().nextInt(1, Integer.MAX_VALUE);
        } while (recallId == modelRecallId || recallId == plainRecallId);
        execute("insert into Recalls (recall_id, recall_date, title, description, official_url) values (?, ?, ?, ?, ?);",
                recallId, date, title, description, "https://www.cpsc.gov/Recalls/test");
        execute("insert into Recall_Products (recall_id, product_name) values (?, ?);", recallId, productName);
        return recallId;
    }

    private int createProduct(int userId, String name, String brand, String model, String upc) throws SQLException {
        return productRepository.createProduct(userId, name, brand, model, upc);
    }

    private Map<String, Object> findMatch(List<Map<String, Object>> matches, int recallId) {
        return matches.stream().filter(match -> match.get("recallId").equals(recallId)).findFirst().orElse(null);
    }

    @BeforeEach
    void setUp() throws SQLException {
        testUserId = createTestUser("Match Test User");
        otherUserId = createTestUser("Other Match Test User");

        modelRecallId = createTestRecall("2026-01-15",
                "Zorblax Recalls Electric Kettles Due to Burn Hazard",
                "This recall involves Zorblax electric kettles with model numbers ZK-100 and ZK-200.",
                "Zorblax Electric Kettles");
        execute("insert into Recall_UPCs (recall_id, upc) values (?, ?);", modelRecallId, "001122334455");
        execute("insert into Recall_Hazards (recall_id, hazard_description) values (?, ?);", modelRecallId, "Burn");
        execute("insert into Recall_Remedies (recall_id, remedy_description) values (?, ?);", modelRecallId, "Refund");

        plainRecallId = createTestRecall("2025-06-01",
                "Zorblax Recalls Electric Kettles Due to Shock Hazard",
                "This recall involves Zorblax electric kettles sold online in 2025.",
                "Zorblax Electric Kettles");
    }

    @AfterEach
    void cleanUp() throws SQLException {
        // Deleting users removes their products and matches through cascades
        execute("delete from Users where user_id in (?, ?);", testUserId, otherUserId);
        execute("delete from Recalls where recall_id in (?, ?);", modelRecallId, plainRecallId);
    }

    // ---- Matching rules against the database ----

    @Test
    void testNameAndBrandMatchesMultipleNotices() throws SQLException {
        int kettle = createProduct(testUserId, "Electric Kettle", "Zorblax", null, null);

        Map<String, Object> summary = matchService.checkForRecalls(testUserId);
        assertEquals(1, summary.get("checkedProducts"));
        assertEquals(2, summary.get("newMatches"));
        assertEquals(2, summary.get("totalMatches"));

        List<Map<String, Object>> matches = matchService.getMatches(testUserId, null, kettle);
        assertEquals(2, matches.size());
        Map<String, Object> modelRecallMatch = findMatch(matches, modelRecallId);
        assertNotNull(modelRecallMatch);
        assertEquals("NEW", modelRecallMatch.get("status"));
        assertEquals(List.of("Burn"), modelRecallMatch.get("hazards"));
        assertEquals(List.of("Refund"), modelRecallMatch.get("remedies"));
        assertTrue(((String) modelRecallMatch.get("matchReason")).startsWith("Name and brand match"));

        List<Map<String, Object>> multiple = matchService.getMultipleNoticeProducts(testUserId);
        assertEquals(1, multiple.size());
        assertEquals(kettle, multiple.get(0).get("userProductId"));
        assertEquals(2, multiple.get(0).get("noticeCount"));
    }

    @Test
    void testExactUpcMatchWithoutBrand() throws SQLException {
        createProduct(testUserId, "Kettle", null, null, "001122334455");

        matchService.checkForRecalls(testUserId);

        List<Map<String, Object>> matches = matchService.getMatches(testUserId, null, null);
        assertEquals(1, matches.size());
        assertEquals(modelRecallId, matches.get(0).get("recallId"));
        assertTrue(((String) matches.get(0).get("matchReason")).startsWith("Exact UPC match"));
        assertTrue(matchService.getMultipleNoticeProducts(testUserId).isEmpty());
    }

    @Test
    void testExactModelAndBrandMatch() throws SQLException {
        createProduct(testUserId, "Kettle", "Zorblax", "zk100", null);

        matchService.checkForRecalls(testUserId);

        Map<String, Object> match = findMatch(matchService.getMatches(testUserId, null, null), modelRecallId);
        assertNotNull(match);
        assertTrue(((String) match.get("matchReason")).startsWith("Model number match"));
    }

    @Test
    void testConflictingModelOnlyMatchesRecallWithoutModels() throws SQLException {
        createProduct(testUserId, "Electric Kettle", "Zorblax", "ZK-999", null);

        matchService.checkForRecalls(testUserId);

        List<Map<String, Object>> matches = matchService.getMatches(testUserId, null, null);
        assertEquals(1, matches.size());
        assertEquals(plainRecallId, matches.get(0).get("recallId"));
    }

    @Test
    void testBrandlessSpecificNameMatches() throws SQLException {
        createProduct(testUserId, "Zorblax Kettle", null, null, null);

        matchService.checkForRecalls(testUserId);

        List<Map<String, Object>> matches = matchService.getMatches(testUserId, null, null);
        assertEquals(2, matches.size());
        for (Map<String, Object> match : matches) {
            assertTrue(((String) match.get("matchReason")).startsWith("Name match"));
        }
    }

    @Test
    void testBrandlessModelMatches() throws SQLException {
        createProduct(testUserId, "Kettle", null, "ZK-100", null);

        matchService.checkForRecalls(testUserId);

        List<Map<String, Object>> matches = matchService.getMatches(testUserId, null, null);
        assertEquals(1, matches.size());
        assertEquals(modelRecallId, matches.get(0).get("recallId"));
        assertTrue(((String) matches.get(0).get("matchReason")).contains("No brand was entered"));
    }

    @Test
    void testDescriptionFallbackWithBrand() throws SQLException {
        // "online" appears only in the plain recall's description
        createProduct(testUserId, "Online Kettle", "Zorblax", null, null);

        matchService.checkForRecalls(testUserId);

        List<Map<String, Object>> matches = matchService.getMatches(testUserId, null, null);
        assertEquals(1, matches.size());
        assertEquals(plainRecallId, matches.get(0).get("recallId"));
        assertTrue(((String) matches.get(0).get("matchReason")).contains("description"));
    }

    @Test
    void testMissingIdentifiersAndUnrelatedProductsDoNotMatch() throws SQLException {
        // A one-word name without a brand is too generic to match on its own
        createProduct(testUserId, "Kettle", null, null, null);
        createProduct(testUserId, "Toaster", "Zorblax", null, null);
        createProduct(testUserId, "Desk Lamp", "Qwvertyx", "DL-42", "998877665544");

        Map<String, Object> summary = matchService.checkForRecalls(testUserId);

        assertEquals(3, summary.get("checkedProducts"));
        assertEquals(0, summary.get("totalMatches"));
    }

    @Test
    void testReceiptConfirmedProductsAreChecked() throws SQLException {
        // A product confirmed from a receipt is a User_Products row with a receipt_id
        int receiptId = insert("insert into Receipts (user_id, file_name, status) values (?, ?, ?);",
                testUserId, "test_receipt.jpg", "APPROVED");
        int kettle = createProduct(testUserId, "Kettle", null, null, "001122334455");
        assertEquals(1, execute("update User_Products set receipt_id = ? where user_product_id = ? and user_id = ?;",
                receiptId, kettle, testUserId));

        Map<String, Object> summary = matchService.checkForRecalls(testUserId);
        assertEquals(1, summary.get("newMatches"));
        assertEquals(modelRecallId, matchService.getMatches(testUserId, null, kettle).get(0).get("recallId"));

        // Deleting the receipt keeps the product (receipt_id becomes NULL) and its match
        execute("delete from Receipts where receipt_id = ?;", receiptId);
        assertEquals(1, matchRepository.countMatchesForUser(testUserId));
        assertEquals(0, matchService.checkForRecalls(testUserId).get("newMatches"));
        assertEquals(1, matchRepository.countMatchesForUser(testUserId));
    }

    // ---- Lifecycle ----

    @Test
    void testRepeatedCheckKeepsMatchesStatusesAndTimestamps() throws SQLException {
        createProduct(testUserId, "Electric Kettle", "Zorblax", null, null);
        matchService.checkForRecalls(testUserId);

        Map<String, Object> before = findMatch(matchService.getMatches(testUserId, null, null), modelRecallId);
        int matchId = (Integer) before.get("matchId");
        matchService.updateStatus(testUserId, matchId, "DISMISSED");

        Map<String, Object> summary = matchService.checkForRecalls(testUserId);
        assertEquals(0, summary.get("newMatches"));
        assertEquals(2, summary.get("totalMatches"));

        Map<String, Object> after = matchService.getMatch(testUserId, matchId);
        assertEquals("DISMISSED", after.get("status"));
        assertEquals(before.get("matchedAt"), after.get("matchedAt"));
        assertEquals(1, matchService.getMatches(testUserId, "DISMISSED", null).size());
    }

    @Test
    void testStatusTransitionsPersist() throws SQLException {
        createProduct(testUserId, "Kettle", null, null, "001122334455");
        matchService.checkForRecalls(testUserId);
        int matchId = (Integer) matchService.getMatches(testUserId, null, null).get(0).get("matchId");

        assertEquals("VIEWED", matchService.updateStatus(testUserId, matchId, "VIEWED").get("status"));
        assertEquals("VIEWED", matchService.updateStatus(testUserId, matchId, "VIEWED").get("status"));
        assertThrows(IllegalStateException.class, () -> matchService.updateStatus(testUserId, matchId, "NEW"));
        assertEquals("DISMISSED", matchService.updateStatus(testUserId, matchId, "DISMISSED").get("status"));
        assertThrows(IllegalStateException.class, () -> matchService.updateStatus(testUserId, matchId, "VIEWED"));
        assertEquals("DISMISSED", matchService.getMatch(testUserId, matchId).get("status"));
    }

    @Test
    void testStaleMatchIsRemovedOnRecheck() throws SQLException {
        createProduct(testUserId, "Electric Kettle", "Zorblax", null, null);
        matchService.checkForRecalls(testUserId);
        assertEquals(2, matchRepository.countMatchesForUser(testUserId));

        // The plain recall no longer describes kettles
        execute("update Recalls set title = ?, description = ? where recall_id = ?;", "Zorblax Recalls Toasters Due to Fire Hazard",
                "This recall involves Zorblax toasters sold online in 2025.", plainRecallId);
        execute("update Recall_Products set product_name = ? where recall_id = ?;", "Zorblax Toasters", plainRecallId);

        matchService.checkForRecalls(testUserId);

        List<Map<String, Object>> matches = matchService.getMatches(testUserId, null, null);
        assertEquals(1, matches.size());
        assertEquals(modelRecallId, matches.get(0).get("recallId"));
    }

    @Test
    void testEditedProductClearsMatchesUntilRecheck() throws SQLException {
        int kettle = createProduct(testUserId, "Electric Kettle", "Zorblax", null, null);
        matchService.checkForRecalls(testUserId);
        assertEquals(2, matchRepository.countMatchesForUser(testUserId));

        // The inventory update removes outdated matches in the same transaction
        assertTrue(productRepository.updateProduct(testUserId, kettle, "Electric Kettle", "Plimvex", null, null));
        assertEquals(0, matchRepository.countMatchesForUser(testUserId));

        // The new brand no longer matches either recall
        matchService.checkForRecalls(testUserId);
        assertEquals(0, matchRepository.countMatchesForUser(testUserId));
    }

    @Test
    void testDeletedProductRemovesMatches() throws SQLException {
        int kettle = createProduct(testUserId, "Electric Kettle", "Zorblax", null, null);
        matchService.checkForRecalls(testUserId);

        assertTrue(productRepository.deleteProduct(testUserId, kettle));

        assertEquals(0, matchRepository.countMatchesForUser(testUserId));
        assertTrue(matchService.getMultipleNoticeProducts(testUserId).isEmpty());
    }

    @Test
    void testOtherUsersCannotSeeOrChangeMatches() throws SQLException {
        createProduct(testUserId, "Kettle", null, null, "001122334455");
        matchService.checkForRecalls(testUserId);
        int matchId = (Integer) matchService.getMatches(testUserId, null, null).get(0).get("matchId");

        assertNull(matchService.getMatch(otherUserId, matchId));
        assertNull(matchService.updateStatus(otherUserId, matchId, "DISMISSED"));
        assertTrue(matchService.getMatches(otherUserId, null, null).isEmpty());
        assertEquals(0, matchService.checkForRecalls(otherUserId).get("totalMatches"));

        // The owner's match is unchanged
        assertEquals("NEW", matchService.getMatch(testUserId, matchId).get("status"));
    }
}
