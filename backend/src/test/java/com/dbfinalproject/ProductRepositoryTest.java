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

    private Integer queryInt(String sql, Object... args) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, args);
            try (ResultSet rows = statement.executeQuery()) {
                if (rows.next()) return rows.getObject(1, Integer.class);
            }
            throw new SQLException("Test row not found.");
        }
    }

    private int createTestUser(String username) throws SQLException {
        return insert("insert into Users (email, password, username) values (?, ?, ?);",
                UUID.randomUUID() + "@example.com", "TEST_ONLY_NOT_A_REAL_PASSWORD", username);
    }

    private int createTestReceipt() throws SQLException {
        return insert("insert into Receipts (user_id, file_name, status) values (?, ?, ?);",
                testUserId, "test_receipt.jpg", "APPROVED");
    }

    private void associateTestReceipt(int productId, int receiptId) throws SQLException {
        assertEquals(1, execute("update User_Products set receipt_id = ? where user_product_id = ? and user_id = ?;",
                receiptId, productId, testUserId));
    }

    private int createTestRecall() throws SQLException {
        int recallId = -java.util.concurrent.ThreadLocalRandom.current().nextInt(1, Integer.MAX_VALUE);
        execute("insert into Recalls (recall_id, title) values (?, ?);", recallId, "Temporary Test Recall");
        testRecallId = recallId;
        return recallId;
    }

    private void createTestMatch(int productId, int recallId) throws SQLException {
        execute("insert into Recall_Matches (user_product_id, recall_id, match_reason, status) values (?, ?, ?, ?);",
                productId, recallId, "Temporary test match", "NEW");
    }

    private Integer getProductReceiptId(int productId) throws SQLException {
        return queryInt("select receipt_id from User_Products where user_product_id = ? and user_id = ?;", productId, testUserId);
    }

    private int countProductMatches(int productId) throws SQLException {
        return queryInt("select count(*) from Recall_Matches where user_product_id = ?;", productId);
    }

    private int createCoffeeMaker() throws SQLException {
        return productRepository.createProduct(testUserId, "Coffee Maker", "Hamilton Beach", "CM-100", "012345678901");
    }

    private int createMatchedRecall(int productId) throws SQLException {
        int recallId = createTestRecall();
        createTestMatch(productId, recallId);
        assertEquals(1, countProductMatches(productId));
        return recallId;
    }

    private void assertProduct(Map<String, Object> product, String name, String brand, String model, String upc) {
        assertNotNull(product);
        assertEquals(name, product.get("productName"));
        assertEquals(brand, product.get("brand"));
        assertEquals(model, product.get("modelNumber"));
        assertEquals(upc, product.get("upc"));
    }

    private void assertSingleProduct(List<Map<String, Object>> products, int productId) {
        assertEquals(1, products.size());
        assertEquals(productId, products.get(0).get("userProductId"));
    }

    @BeforeEach
    void setUp() throws SQLException {
        testUserId = createTestUser("Inventory Test User");
        otherUserId = createTestUser("Other Test User");
    }

    @AfterEach
    void cleanUp() throws SQLException {
        execute("delete from Users where user_id in (?, ?);", testUserId, otherUserId);
        if (testRecallId != null) execute("delete from Recalls where recall_id = ?;", testRecallId);
    }

    @Test
    void testCreateAndRetrieveProduct() throws SQLException {
        int productId = productRepository.createProduct(testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901");
        assertTrue(productId > 0);
        Map<String, Object> product = productRepository.findProductById(testUserId, productId);
        assertProduct(product, "Coffee Maker", "Test Brand", "CM-100", "012345678901");
        assertEquals(productId, product.get("userProductId"));
        assertNotNull(product.get("addedAt"));
    }

    @Test
    void testFindAllProducts() throws SQLException {
        int productId1 = productRepository.createProduct(testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901");
        int productId2 = productRepository.createProduct(testUserId, "Toaster", "Another Brand", "T-200", "012345678902");
        int otherProductId = productRepository.createProduct(otherUserId, "Blender", "Test Brand", "B-300", "012345678903");
        List<Map<String, Object>> products = productRepository.findAllProducts(testUserId, null, null);
        assertEquals(2, products.size());
        assertEquals(productId2, products.get(0).get("userProductId"));
        assertEquals(productId1, products.get(1).get("userProductId"));
        List<Map<String, Object>> otherProducts = productRepository.findAllProducts(otherUserId, null, null);
        assertEquals(1, otherProducts.size());
        assertEquals(otherProductId, otherProducts.get(0).get("userProductId"));
    }

    @Test
    void testNullableAttributes() throws SQLException {
        int productId = productRepository.createProduct(testUserId, "Unknown Product", null, null, null);
        Map<String, Object> product = productRepository.findProductById(testUserId, productId);
        assertNotNull(product);
        assertEquals("Unknown Product", product.get("productName"));
        assertNull(product.get("brand"));
        assertNull(product.get("modelNumber"));
        assertNull(product.get("upc"));
        assertNotNull(product.get("addedAt"));
    }

    @Test
    void testSearchProducts() throws SQLException {
        int productId = createCoffeeMaker();
        productRepository.createProduct(testUserId, "Toaster", "Cuisinart", "T-200", "012345678902");
        productRepository.createProduct(otherUserId, "Coffee Maker", "Hamilton Beach", "CM-100", "012345678901");
        for (String q : List.of("Coffee", "Hamilton", "CM-100", "012345678901")) {
            assertSingleProduct(productRepository.findAllProducts(testUserId, q, null), productId);
        }
        assertTrue(productRepository.findAllProducts(testUserId, "Nonexistent Product", null).isEmpty());
    }

    @Test
    void testBrandFilter() throws SQLException {
        productRepository.createProduct(testUserId, "Coffee Maker", "Hamilton Beach", null, null);
        productRepository.createProduct(testUserId, "Blender", "Hamilton Beach", null, null);
        productRepository.createProduct(testUserId, "Toaster", "Cuisinart", null, null);
        productRepository.createProduct(otherUserId, "Mixer", "Hamilton Beach", null, null);
        List<Map<String, Object>> products = productRepository.findAllProducts(testUserId, null, "Hamilton Beach");
        assertEquals(2, products.size());
        for (Map<String, Object> product : products) {
            assertEquals("Hamilton Beach", product.get("brand"));
        }
        products = productRepository.findAllProducts(testUserId, null, "Nonexistent Brand");
        assertTrue(products.isEmpty());
    }

    @Test
    void testCombinedSearchAndBrandFilter() throws SQLException {
        int productId = productRepository.createProduct(testUserId, "Coffee Maker", "Hamilton Beach", null, null);
        productRepository.createProduct(testUserId, "Coffee Maker", "Cuisinart", null, null);
        productRepository.createProduct(testUserId, "Blender", "Hamilton Beach", null, null);
        List<Map<String, Object>> products = productRepository.findAllProducts(testUserId, "Coffee", "Hamilton Beach");
        assertSingleProduct(products, productId);
    }

    @Test
    void testUpdateProduct() throws SQLException {
        int productId = createCoffeeMaker();
        Map<String, Object> originalProduct = productRepository.findProductById(testUserId, productId);
        assertNotNull(originalProduct);
        assertTrue(productRepository.updateProduct(testUserId, productId, "Deluxe Coffee Maker", "Cuisinart", "CM-200", "012345678902"));
        Map<String, Object> updatedProduct = productRepository.findProductById(testUserId, productId);
        assertProduct(updatedProduct, "Deluxe Coffee Maker", "Cuisinart", "CM-200", "012345678902");
        assertEquals(productId, updatedProduct.get("userProductId"));
        assertEquals(originalProduct.get("addedAt"), updatedProduct.get("addedAt"));
    }

    @Test
    void testOwnershipRestrictions() throws SQLException {
        int productId = createCoffeeMaker();
        assertNull(productRepository.findProductById(otherUserId, productId));
        assertFalse(productRepository.updateProduct(otherUserId, productId, "Unauthorized Update", null, null, null));
        assertFalse(productRepository.deleteProduct(otherUserId, productId));
        Map<String, Object> product = productRepository.findProductById(testUserId, productId);
        assertProduct(product, "Coffee Maker", "Hamilton Beach", "CM-100", "012345678901");
    }

    @Test
    void testPreserveReceiptAssociation() throws SQLException {
        int receiptId = createTestReceipt();
        int productId = createCoffeeMaker();
        associateTestReceipt(productId, receiptId);
        assertEquals(receiptId, getProductReceiptId(productId));
        assertTrue(productRepository.updateProduct(testUserId, productId, "Deluxe Coffee Maker", "Hamilton Beach", "CM-200", "012345678902"));
        assertEquals(receiptId, getProductReceiptId(productId));
    }

    @Test
    void testPreserveUnchangedProductMatches() throws SQLException {
        int productId = createCoffeeMaker();
        createMatchedRecall(productId);
        assertTrue(productRepository.updateProduct(testUserId, productId, "Coffee Maker", "Hamilton Beach", "CM-100", "012345678901"));
        assertEquals(1, countProductMatches(productId));
    }

    @Test
    void testClearOutdatedRecallMatches() throws SQLException {
        int productId = createCoffeeMaker();
        createMatchedRecall(productId);
        assertTrue(productRepository.updateProduct(testUserId, productId, "Coffee Maker", "Hamilton Beach", "CM-200", "012345678901"));
        assertEquals(0, countProductMatches(productId));
        Map<String, Object> product = productRepository.findProductById(testUserId, productId);
        assertNotNull(product);
        assertEquals("CM-200", product.get("modelNumber"));
    }

    @Test
    void testUpdateRollback() throws SQLException {
        int productId = createCoffeeMaker();
        createMatchedRecall(productId);
        assertThrows(SQLException.class, () ->
                productRepository.updateProduct(testUserId, productId, null, "Cuisinart", "CM-200", "012345678902"));
        Map<String, Object> product = productRepository.findProductById(testUserId, productId);
        assertProduct(product, "Coffee Maker", "Hamilton Beach", "CM-100", "012345678901");
        assertEquals(1, countProductMatches(productId));
    }

    @Test
    void testDeleteProduct() throws SQLException {
        int productId = createCoffeeMaker();
        int recallId = createMatchedRecall(productId);
        assertTrue(productRepository.deleteProduct(testUserId, productId));
        assertNull(productRepository.findProductById(testUserId, productId));
        assertEquals(0, countProductMatches(productId));
        assertEquals(recallId, queryInt("select recall_id from Recalls where recall_id = ?;", recallId));
        assertFalse(productRepository.deleteProduct(testUserId, productId));
    }
}