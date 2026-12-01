package com.dbfinalproject;

import com.dbfinalproject.repository.ProductRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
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

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ProductRepositoryTest {

    @Autowired
    private DataSource dataSource;

    @Autowired
    private ProductRepository productRepository;

    private int testUserId;
    private int otherUserId;
    private Integer testRecallId;

    /**
     * Creates a temporary user for repository testing.
     *
     * @param username the username of the test user
     * @return the generated user ID
     * @throws SQLException if a database access error occurs
     */
    private int createTestUser(String username) throws SQLException {

        String sql = """
            insert into Users (email, password, username)
            values (?, ?, ?);
            """;

        String email = UUID.randomUUID() + "@example.com";

        try (Connection connection = dataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement(
                    sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setString(1, email);
            statement.setString(2, "TEST_ONLY_NOT_A_REAL_PASSWORD");
            statement.setString(3, username);

            statement.executeUpdate();

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {

                if (generatedKeys.next()) {
                    return generatedKeys.getInt(1);
                }
            }

            throw new SQLException("Failed to create test user.");
        }
    }

    /**
     * Creates a temporary receipt belonging to the test user.
     *
     * @return the generated receipt ID
     * @throws SQLException if a database access error occurs
     */
    private int createTestReceipt() throws SQLException {

        String sql = """
            insert into Receipts (user_id, file_name, status)
            values (?, ?, ?);
            """;

        try (Connection connection = dataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement(
                sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setInt(1, testUserId);
            statement.setString(2, "test_receipt.jpg");
            statement.setString(3, "APPROVED");

            statement.executeUpdate();

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {

                if (generatedKeys.next()) {
                    return generatedKeys.getInt(1);
                }
            }

            throw new SQLException("Failed to create test receipt.");
        }
    }

    /**
     * Associates a test product with a temporary receipt.
     */
    private void associateTestReceipt(int productId, int receiptId) throws SQLException {

        String sql = """
            update User_Products
            set receipt_id = ?
            where user_product_id = ?
            and user_id = ?;
            """;

        try (Connection connection = dataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, receiptId);
            statement.setInt(2, productId);
            statement.setInt(3, testUserId);

            assertEquals(1, statement.executeUpdate());
        }
    }

    /**
     * Creates a temporary recall for repository testing.
     */
    private int createTestRecall() throws SQLException {

        int recallId = -java.util.concurrent.ThreadLocalRandom.current()
            .nextInt(1, Integer.MAX_VALUE);

        String sql = """
            insert into Recalls (recall_id, title)
            values (?, ?);
            """;

        try (Connection connection = dataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, recallId);
            statement.setString(2, "Temporary Test Recall");

            statement.executeUpdate();

            testRecallId = recallId;

            return recallId;
        }
    }

    /**
     * Creates a recall match for a test product.
     */
    private void createTestMatch(int productId, int recallId) throws SQLException {

        String sql = """
            insert into Recall_Matches
                (user_product_id, recall_id, match_reason, status)
            values (?, ?, ?, ?);
            """;

        try (Connection connection = dataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, productId);
            statement.setInt(2, recallId);
            statement.setString(3, "Temporary test match");
            statement.setString(4, "NEW");

            statement.executeUpdate();
        }
    }

    /**
     * Retrieves the receipt ID associated with a test product.
     */
    private Integer getProductReceiptId(int productId) throws SQLException {

        String sql = """
            select receipt_id
            from User_Products
            where user_product_id = ?
            and user_id = ?;
            """;

        try (Connection connection = dataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, productId);
            statement.setInt(2, testUserId);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (resultSet.next()) {
                    return resultSet.getObject("receipt_id", Integer.class);
                }
            }
        }

        throw new SQLException("Test product not found.");
    }

    /**
     * Counts the recall matches associated with a test product.
     */
    private int countProductMatches(int productId) throws SQLException {

        String sql = """
            select count(*)
            from Recall_Matches
            where user_product_id = ?;
            """;

        try (Connection connection = dataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, productId);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (resultSet.next()) {
                    return resultSet.getInt(1);
                }
            }
        }

        throw new SQLException("Failed to count recall matches.");
    }

    @BeforeEach
    void setUp() throws SQLException {

        testUserId = createTestUser("Inventory Test User");
        otherUserId = createTestUser("Other Test User");
    }

    @AfterEach
    void cleanUp() throws SQLException {

        String deleteUsersSql = """
            delete from Users
            where user_id in (?, ?);
            """;

        String deleteRecallSql = """
            delete from Recalls
            where recall_id = ?;
            """;

        try (Connection connection = dataSource.getConnection()) {

            try (PreparedStatement statement =
                    connection.prepareStatement(deleteUsersSql)) {

                statement.setInt(1, testUserId);
                statement.setInt(2, otherUserId);

                statement.executeUpdate();
            }

            if (testRecallId != null) {

                try (PreparedStatement statement =
                        connection.prepareStatement(deleteRecallSql)) {

                    statement.setInt(1, testRecallId);

                    statement.executeUpdate();
                }
            }
        }
    }

    @Test
    void testCreateAndRetrieveProduct() throws SQLException {

        int productId = productRepository.createProduct(
            testUserId,
            "Coffee Maker",
            "Test Brand",
            "CM-100",
            "012345678901"
        );

        assertTrue(productId > 0);

        Map<String, Object> product =
            productRepository.findProductById(testUserId, productId);

        assertNotNull(product);

        assertEquals(productId, product.get("userProductId"));
        assertEquals("Coffee Maker", product.get("productName"));
        assertEquals("Test Brand", product.get("brand"));
        assertEquals("CM-100", product.get("modelNumber"));
        assertEquals("012345678901", product.get("upc"));
        assertNotNull(product.get("addedAt"));
    }

    @Test
    void testFindAllProducts() throws SQLException {

        int productId1 = productRepository.createProduct(
            testUserId,
            "Coffee Maker",
            "Test Brand",
            "CM-100",
            "012345678901"
        );

        int productId2 = productRepository.createProduct(
            testUserId,
            "Toaster",
            "Another Brand",
            "T-200",
            "012345678902"
        );

        int otherProductId = productRepository.createProduct(
            otherUserId,
            "Blender",
            "Test Brand",
            "B-300",
            "012345678903"
        );

        List<Map<String, Object>> products =
            productRepository.findAllProducts(testUserId, null, null);

        assertEquals(2, products.size());

        assertEquals(productId2, products.get(0).get("userProductId"));
        assertEquals(productId1, products.get(1).get("userProductId"));

        List<Map<String, Object>> otherProducts =
            productRepository.findAllProducts(otherUserId, null, null);

        assertEquals(1, otherProducts.size());
        assertEquals(otherProductId, otherProducts.get(0).get("userProductId"));
    }

    @Test
    void testNullableAttributes() throws SQLException {

        int productId = productRepository.createProduct(
            testUserId,
            "Unknown Product",
            null,
            null,
            null
        );

        Map<String, Object> product =
            productRepository.findProductById(testUserId, productId);

        assertNotNull(product);

        assertEquals("Unknown Product", product.get("productName"));
        assertNull(product.get("brand"));
        assertNull(product.get("modelNumber"));
        assertNull(product.get("upc"));
        assertNotNull(product.get("addedAt"));
    }

    @Test
    void testSearchProducts() throws SQLException {

        int productId = productRepository.createProduct(
            testUserId,
            "Coffee Maker",
            "Hamilton Beach",
            "CM-100",
            "012345678901"
        );

        productRepository.createProduct(
            testUserId,
            "Toaster",
            "Cuisinart",
            "T-200",
            "012345678902"
        );

        productRepository.createProduct(
            otherUserId,
            "Coffee Maker",
            "Hamilton Beach",
            "CM-100",
            "012345678901"
        );

        // Search by product name
        List<Map<String, Object>> products =
            productRepository.findAllProducts(testUserId, "Coffee", null);

        assertEquals(1, products.size());
        assertEquals(productId, products.get(0).get("userProductId"));

        // Search by brand
        products = productRepository.findAllProducts(
            testUserId, "Hamilton", null);

        assertEquals(1, products.size());
        assertEquals(productId, products.get(0).get("userProductId"));

        // Search by model number
        products = productRepository.findAllProducts(
            testUserId, "CM-100", null);

        assertEquals(1, products.size());
        assertEquals(productId, products.get(0).get("userProductId"));

        // Search by UPC
        products = productRepository.findAllProducts(
            testUserId, "012345678901", null);

        assertEquals(1, products.size());
        assertEquals(productId, products.get(0).get("userProductId"));

        // Search for a nonexistent product
        products = productRepository.findAllProducts(
            testUserId, "Nonexistent Product", null);

        assertTrue(products.isEmpty());
    }

    @Test
    void testBrandFilter() throws SQLException {

        productRepository.createProduct(
            testUserId, "Coffee Maker", "Hamilton Beach", null, null);

        productRepository.createProduct(
            testUserId, "Blender", "Hamilton Beach", null, null);

        productRepository.createProduct(
            testUserId, "Toaster", "Cuisinart", null, null);

        productRepository.createProduct(
            otherUserId, "Mixer", "Hamilton Beach", null, null);

        List<Map<String, Object>> products =
            productRepository.findAllProducts(
                testUserId, null, "Hamilton Beach");

        assertEquals(2, products.size());

        for (Map<String, Object> product : products) {
            assertEquals("Hamilton Beach", product.get("brand"));
        }

        // Filter by a nonexistent brand
        products = productRepository.findAllProducts(
            testUserId, null, "Nonexistent Brand");

        assertTrue(products.isEmpty());
    }

    @Test
    void testCombinedSearchAndBrandFilter() throws SQLException {

        int productId = productRepository.createProduct(
            testUserId, "Coffee Maker", "Hamilton Beach", null, null);

        productRepository.createProduct(
            testUserId, "Coffee Maker", "Cuisinart", null, null);

        productRepository.createProduct(
            testUserId, "Blender", "Hamilton Beach", null, null);

        List<Map<String, Object>> products =
            productRepository.findAllProducts(
                testUserId, "Coffee", "Hamilton Beach");

        assertEquals(1, products.size());
        assertEquals(productId, products.get(0).get("userProductId"));
    }

    @Test
    void testUpdateProduct() throws SQLException {

        int productId = productRepository.createProduct(
            testUserId,
            "Coffee Maker",
            "Hamilton Beach",
            "CM-100",
            "012345678901"
        );

        Map<String, Object> originalProduct =
            productRepository.findProductById(testUserId, productId);

        assertNotNull(originalProduct);

        // Update the product
        boolean updated = productRepository.updateProduct(
            testUserId,
            productId,
            "Deluxe Coffee Maker",
            "Cuisinart",
            "CM-200",
            "012345678902"
        );

        assertTrue(updated);

        // Retrieve the updated product
        Map<String, Object> updatedProduct =
            productRepository.findProductById(testUserId, productId);

        assertNotNull(updatedProduct);

        assertEquals(productId, updatedProduct.get("userProductId"));
        assertEquals("Deluxe Coffee Maker", updatedProduct.get("productName"));
        assertEquals("Cuisinart", updatedProduct.get("brand"));
        assertEquals("CM-200", updatedProduct.get("modelNumber"));
        assertEquals("012345678902", updatedProduct.get("upc"));

        // Verify that the original addedAt value is preserved
        assertEquals(
            originalProduct.get("addedAt"),
            updatedProduct.get("addedAt")
        );
    }

    @Test
    void testOwnershipRestrictions() throws SQLException {

        int productId = productRepository.createProduct(
            testUserId,
            "Coffee Maker",
            "Hamilton Beach",
            "CM-100",
            "012345678901"
        );

        // Attempt to retrieve another user's product
        assertNull(
            productRepository.findProductById(otherUserId, productId)
        );

        // Attempt to update another user's product
        boolean updated = productRepository.updateProduct(
            otherUserId,
            productId,
            "Unauthorized Update",
            null,
            null,
            null
        );

        assertFalse(updated);

        // Attempt to delete another user's product
        boolean deleted = productRepository.deleteProduct(
            otherUserId, productId);

        assertFalse(deleted);

        // Verify that the original product still exists
        Map<String, Object> product =
            productRepository.findProductById(testUserId, productId);

        assertNotNull(product);

        // Verify that its attributes have not changed
        assertEquals("Coffee Maker", product.get("productName"));
        assertEquals("Hamilton Beach", product.get("brand"));
        assertEquals("CM-100", product.get("modelNumber"));
        assertEquals("012345678901", product.get("upc"));
    }

    @Test
    void testPreserveReceiptAssociation() throws SQLException {

        int receiptId = createTestReceipt();

        int productId = productRepository.createProduct(
            testUserId,
            "Coffee Maker",
            "Hamilton Beach",
            "CM-100",
            "012345678901"
        );

        associateTestReceipt(productId, receiptId);

        // Verify the initial receipt association
        assertEquals(receiptId, getProductReceiptId(productId));

        // Update the product
        boolean updated = productRepository.updateProduct(
            testUserId,
            productId,
            "Deluxe Coffee Maker",
            "Hamilton Beach",
            "CM-200",
            "012345678902"
        );

        assertTrue(updated);

        // Verify that the receipt association is preserved
        assertEquals(receiptId, getProductReceiptId(productId));
    }

    @Test
    void testPreserveUnchangedProductMatches() throws SQLException {

        int productId = productRepository.createProduct(
            testUserId,
            "Coffee Maker",
            "Hamilton Beach",
            "CM-100",
            "012345678901"
        );

        int recallId = createTestRecall();

        createTestMatch(productId, recallId);

        assertEquals(1, countProductMatches(productId));

        // Update using the exact same attribute values
        boolean updated = productRepository.updateProduct(
            testUserId,
            productId,
            "Coffee Maker",
            "Hamilton Beach",
            "CM-100",
            "012345678901"
        );

        assertTrue(updated);

        // Verify that the recall match still exists
        assertEquals(1, countProductMatches(productId));
    }

    @Test
    void testClearOutdatedRecallMatches() throws SQLException {

        int productId = productRepository.createProduct(
            testUserId,
            "Coffee Maker",
            "Hamilton Beach",
            "CM-100",
            "012345678901"
        );

        int recallId = createTestRecall();

        createTestMatch(productId, recallId);

        assertEquals(1, countProductMatches(productId));

        // Change the model number
        boolean updated = productRepository.updateProduct(
            testUserId,
            productId,
            "Coffee Maker",
            "Hamilton Beach",
            "CM-200",
            "012345678901"
        );

        assertTrue(updated);

        // Verify that the outdated recall match was deleted
        assertEquals(0, countProductMatches(productId));

        // Verify that the product still exists and was updated
        Map<String, Object> product =
            productRepository.findProductById(testUserId, productId);

        assertNotNull(product);
        assertEquals("CM-200", product.get("modelNumber"));
    }

    @Test
    void testUpdateRollback() throws SQLException {

        int productId = productRepository.createProduct(
            testUserId,
            "Coffee Maker",
            "Hamilton Beach",
            "CM-100",
            "012345678901"
        );

        int recallId = createTestRecall();

        createTestMatch(productId, recallId);

        assertEquals(1, countProductMatches(productId));

        // Attempt an invalid update
        assertThrows(SQLException.class, () -> {
            productRepository.updateProduct(
                testUserId,
                productId,
                null,
                "Cuisinart",
                "CM-200",
                "012345678902"
            );
        });

        // Verify that the original product remains unchanged
        Map<String, Object> product =
            productRepository.findProductById(testUserId, productId);

        assertNotNull(product);
        assertEquals("Coffee Maker", product.get("productName"));
        assertEquals("Hamilton Beach", product.get("brand"));
        assertEquals("CM-100", product.get("modelNumber"));
        assertEquals("012345678901", product.get("upc"));

        // Verify that the recall match was preserved
        assertEquals(1, countProductMatches(productId));
    }

    @Test
    void testDeleteProduct() throws SQLException {

        int productId = productRepository.createProduct(
            testUserId,
            "Coffee Maker",
            "Hamilton Beach",
            "CM-100",
            "012345678901"
        );

        int recallId = createTestRecall();

        createTestMatch(productId, recallId);

        assertEquals(1, countProductMatches(productId));

        // Delete the product
        boolean deleted = productRepository.deleteProduct(
            testUserId, productId);

        assertTrue(deleted);

        // Verify that the product no longer exists
        assertNull(
            productRepository.findProductById(testUserId, productId)
        );

        // Verify that its recall match was automatically deleted
        assertEquals(0, countProductMatches(productId));

        // Verify that the original recall still exists
        String sql = """
            select recall_id
            from Recalls
            where recall_id = ?;
            """;

        try (Connection connection = dataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, recallId);

            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());
            }
        }

        // Attempt to delete the same product again
        assertFalse(
            productRepository.deleteProduct(testUserId, productId)
        );
    }

}