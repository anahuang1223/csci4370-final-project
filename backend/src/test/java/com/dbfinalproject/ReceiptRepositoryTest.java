package com.dbfinalproject;

import com.dbfinalproject.repository.ReceiptRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import javax.sql.DataSource;
import java.sql.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ReceiptRepositoryTest {
    @Autowired
    private DataSource dataSource;
    @Autowired
    private ReceiptRepository receiptRepository;
    private int testUserId;
    private int otherUserId;

    private int createTestUser() throws SQLException {
        String sql = "insert into Users (email, password, username) values (?, ?, ?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, UUID.randomUUID() + "@example.com");
            statement.setString(2, "TEST_ONLY_NOT_A_REAL_PASSWORD");
            statement.setString(3, "Receipt Test User");
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }
            throw new SQLException("Failed to create test user.");
        }
    }

    @BeforeEach
    void setUp() throws SQLException {
        testUserId = createTestUser();
        otherUserId = createTestUser();
    }

    @AfterEach
    void cleanUp() throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("delete from Users where user_id in (?, ?)")) {
            statement.setInt(1, testUserId);
            statement.setInt(2, otherUserId);
            statement.executeUpdate();
        }
    }

    private Map<String, Object> product() {
        return Map.of("productName", "Coffee Maker", "brand", "Test Brand",
            "modelNumber", "CM-100", "upc", "012345678901");
    }

    private int createReceipt(String status) throws SQLException {
        int id = receiptRepository.createReceipt(testUserId, "receipt.jpg");
        if (!"PENDING".equals(status)) {
            assertTrue(receiptRepository.updateReceiptStatus(testUserId, id, status));
        }
        return id;
    }

    private Map<String, Object> details(int id) throws SQLException {
        return receiptRepository.findReceiptDetails(testUserId, id);
    }

    private List<?> products(int id) throws SQLException {
        return (List<?>) details(id).get("products");
    }

    @Test
    void testCreateAndRetrieveReceipt() throws SQLException {
        int id = createReceipt("PENDING");
        Map<String, Object> receipt = receiptRepository.findReceiptById(testUserId, id);
        assertTrue(id > 0);
        assertNotNull(receipt);
        assertEquals(id, receipt.get("receiptId"));
        assertEquals("receipt.jpg", receipt.get("fileName"));
        assertEquals("PENDING", receipt.get("status"));
        assertNotNull(receipt.get("uploadedAt"));
    }

    @Test
    void testUpdateReceiptStatus() throws SQLException {
        int id = createReceipt("PROCESSED");
        assertEquals("PROCESSED", details(id).get("status"));
        assertFalse(receiptRepository.updateReceiptStatus(testUserId, id, "FAILED"));
    }

    @Test
    void testFailedReceipt() throws SQLException {
        int id = createReceipt("FAILED");
        assertEquals("FAILED", details(id).get("status"));
        assertTrue(products(id).isEmpty());
    }

    @Test
    void testFindAllReceipts() throws SQLException {
        int first = createReceipt("PENDING");
        int second = createReceipt("PENDING");
        receiptRepository.createReceipt(otherUserId, "other.jpg");
        List<Map<String, Object>> receipts = receiptRepository.findAllReceipts(testUserId, null);
        assertEquals(List.of(second, first), receipts.stream().map(r -> r.get("receiptId")).toList());
    }

    @Test
    void testStatusFilter() throws SQLException {
        int id = createReceipt("PROCESSED");
        createReceipt("FAILED");
        List<Map<String, Object>> receipts = receiptRepository.findAllReceipts(testUserId, "PROCESSED");
        assertEquals(1, receipts.size());
        assertEquals(id, receipts.get(0).get("receiptId"));
        assertTrue(receiptRepository.findAllReceipts(testUserId, "APPROVED").isEmpty());
    }

    @Test
    void testOwnershipRestrictions() throws SQLException {
        int id = createReceipt("PENDING");
        assertNull(receiptRepository.findReceiptById(otherUserId, id));
        assertNull(receiptRepository.findReceiptDetails(otherUserId, id));
        assertFalse(receiptRepository.updateReceiptStatus(otherUserId, id, "PROCESSED"));
        assertTrue(receiptRepository.updateReceiptStatus(testUserId, id, "PROCESSED"));
        assertNull(receiptRepository.confirmReceipt(otherUserId, id, List.of(product())));
        assertEquals("PROCESSED", details(id).get("status"));
        assertTrue(products(id).isEmpty());
    }

    @Test
    void testConfirmReceipt() throws SQLException {
        int id = createReceipt("PROCESSED");
        Map<String, Object> receipt = receiptRepository.confirmReceipt(testUserId, id,
            List.of(product(), Map.of("productName", "Toaster")));
        assertEquals("APPROVED", receipt.get("status"));
        List<?> saved = products(id);
        assertEquals(2, saved.size());
        Map<?, ?> first = (Map<?, ?>) saved.get(0);
        product().forEach((key, value) -> assertEquals(value, first.get(key)));
        Map<?, ?> second = (Map<?, ?>) saved.get(1);
        assertEquals("Toaster", second.get("productName"));
        assertNull(second.get("brand"));
        assertNull(second.get("modelNumber"));
        assertNull(second.get("upc"));
    }

    @Test
    void testPreventDuplicateConfirmation() throws SQLException {
        int id = createReceipt("PROCESSED");
        receiptRepository.confirmReceipt(testUserId, id, List.of(product()));
        Map<String, Object> repeated = receiptRepository.confirmReceipt(testUserId, id, List.of(product()));
        assertEquals("APPROVED", repeated.get("status"));
        assertFalse(repeated.containsKey("products"));
        assertEquals(1, products(id).size());
    }

    private void checkConfirmationRejected(String status) throws SQLException {
        int id = createReceipt(status);
        Map<String, Object> receipt = receiptRepository.confirmReceipt(testUserId, id, List.of(product()));
        assertEquals(status, receipt.get("status"));
        assertFalse(receipt.containsKey("products"));
        assertTrue(products(id).isEmpty());
    }

    @Test
    void testCannotConfirmPendingReceipt() throws SQLException {
        checkConfirmationRejected("PENDING");
    }

    @Test
    void testCannotConfirmFailedReceipt() throws SQLException {
        checkConfirmationRejected("FAILED");
    }

    @Test
    void testConfirmationRollback() throws SQLException {
        int id = createReceipt("PROCESSED");
        // The second insert fails, so both inserts must be rolled back.
        assertThrows(SQLException.class, () -> receiptRepository.confirmReceipt(
            testUserId, id, List.of(product(), Map.of())));
        assertEquals("PROCESSED", details(id).get("status"));
        assertTrue(products(id).isEmpty());
    }
}