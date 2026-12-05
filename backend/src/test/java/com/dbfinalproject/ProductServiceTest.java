package com.dbfinalproject;
import com.dbfinalproject.repository.ProductRepository;
import com.dbfinalproject.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

class ProductServiceTest {
    private ProductRepository productRepository;
    private ProductService productService;
    private final int testUserId = 1, testProductId = 10;
    
    @BeforeEach
    void setUp() {
        productRepository = mock(ProductRepository.class);
        productService = new ProductService(productRepository);
    }

    private void assertCreateProduct(Map<String, Object> expected, String[] normalized, String[] input) throws SQLException {
        when(productRepository.createProduct(testUserId, normalized[0], normalized[1], normalized[2], normalized[3])).thenReturn(testProductId);
        when(productRepository.findProductById(testUserId, testProductId)).thenReturn(expected);
        assertEquals(expected, productService.createProduct(testUserId, input[0], input[1], input[2], input[3]));
        verify(productRepository).createProduct(testUserId, normalized[0], normalized[1], normalized[2], normalized[3]);
        verify(productRepository).findProductById(testUserId, testProductId);
    }

    private void assertUpdateProduct(Map<String, Object> expected, String[] normalized, String[] input) throws SQLException {
        when(productRepository.updateProduct(testUserId, testProductId, normalized[0], normalized[1], normalized[2], normalized[3])).thenReturn(true);
        when(productRepository.findProductById(testUserId, testProductId)).thenReturn(expected);
        assertEquals(expected, productService.updateProduct(testUserId, testProductId, input[0], input[1], input[2], input[3]));
        verify(productRepository).updateProduct(testUserId, testProductId, normalized[0], normalized[1], normalized[2], normalized[3]);
        verify(productRepository).findProductById(testUserId, testProductId);
    }

    private Map<String, Object> product(String name, String brand, String model, String upc) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("userProductId", testProductId);
        result.put("productName", name);
        result.put("brand", brand);
        result.put("modelNumber", model);
        result.put("upc", upc);
        return result;
    }

    private void assertInvalid(String message, org.junit.jupiter.api.function.Executable action) {
        assertEquals(message, assertThrows(IllegalArgumentException.class, action).getMessage());
        verifyNoInteractions(productRepository);
    }

    @Test
    void testCreateProductWithNullName() {
        assertInvalid("productName is required.", () -> productService.createProduct(testUserId, null, "Test Brand", "CM-100", "012345678901"));
    }

    @Test
    void testCreateProductWithEmptyName() {
        assertInvalid("productName is required.", () -> productService.createProduct(testUserId, "", "Test Brand", "CM-100", "012345678901"));
    }

    @Test
    void testCreateProductWithBlankName() {
        assertInvalid("productName is required.", () -> productService.createProduct(testUserId, "   ", "Test Brand", "CM-100", "012345678901"));
    }

    @Test
    void testCreateProductWithLongName() {
        assertInvalid("productName cannot exceed 500 characters.", () -> productService.createProduct(testUserId, "A".repeat(501), "Test Brand", "CM-100", "012345678901"));
    }

    @Test
    void testCreateProductWithLongBrand() {
        assertInvalid("brand cannot exceed 255 characters.", () -> productService.createProduct(testUserId, "Coffee Maker", "A".repeat(256), "CM-100", "012345678901"));
    }

    @Test
    void testCreateProductWithLongModelNumber() {
        assertInvalid("modelNumber cannot exceed 255 characters.", () -> productService.createProduct(testUserId, "Coffee Maker", "Test Brand", "A".repeat(256), "012345678901"));
    }

    @Test
    void testCreateProductWithLongUpc() {
        assertInvalid("upc cannot exceed 32 characters.", () -> productService.createProduct(testUserId, "Coffee Maker", "Test Brand", "CM-100", "1".repeat(33)));
    }

    @Test
    void testCreateProductWithMaximumLengthAttributes() throws SQLException {
        String productName = "A".repeat(500);
        String brand = "B".repeat(255);
        String modelNumber = "M".repeat(255);
        String upc = "1".repeat(32);
        Map<String, Object> expectedProduct = Map.of("userProductId", testProductId, "productName", productName, "brand", brand, "modelNumber", modelNumber, "upc", upc);
        assertCreateProduct(expectedProduct,
                new String[] {productName, brand, modelNumber, upc},
                new String[] {productName, brand, modelNumber, upc});
    }

    @Test
    void testCreateProductWithWhitespace() throws SQLException {
        Map<String, Object> expectedProduct = Map.of("userProductId", testProductId, "productName", "Coffee Maker", "brand", "Test Brand", "modelNumber", "CM-100", "upc", "012345678901");
        assertCreateProduct(expectedProduct,
                new String[] {"Coffee Maker", "Test Brand", "CM-100", "012345678901"},
                new String[] {"  Coffee Maker  ", "  Test Brand  ", "  CM-100  ", "  012345678901  "});
    }

    @Test
    void testCreateProductWithNullOptionalAttributes() throws SQLException {
        Map<String, Object> expectedProduct = product("Coffee Maker", null, null, null);
        assertCreateProduct(expectedProduct,
                new String[] {"Coffee Maker", null, null, null},
                new String[] {"Coffee Maker", null, null, null});
    }

    @Test
    void testCreateProductWithBlankOptionalAttributes() throws SQLException {
        Map<String, Object> expectedProduct = product("Coffee Maker", null, null, null);
        assertCreateProduct(expectedProduct,
                new String[] {"Coffee Maker", null, null, null},
                new String[] {"Coffee Maker", "", "   ", ""});
    }

    @Test
    void testGetAllProducts() throws SQLException {
        List<Map<String, Object>> expectedProducts = List.of(Map.of("userProductId", testProductId, "productName", "Coffee Maker"), Map.of("userProductId", 11, "productName", "Blender"));
        when(productRepository.findAllProducts(testUserId, null, null)).thenReturn(expectedProducts);
        assertEquals(expectedProducts, productService.getAllProducts(testUserId, null, null));
        verify(productRepository).findAllProducts(testUserId, null, null);
    }

    @Test
    void testGetAllProductsWithFilters() throws SQLException {
        List<Map<String, Object>> expectedProducts = List.of(Map.of("userProductId", testProductId, "productName", "Coffee Maker", "brand", "Hamilton Beach"));
        when(productRepository.findAllProducts(testUserId, "Coffee", "Hamilton Beach")).thenReturn(expectedProducts);
        assertEquals(expectedProducts, productService.getAllProducts(testUserId, "Coffee", "Hamilton Beach"));
        verify(productRepository).findAllProducts(testUserId, "Coffee", "Hamilton Beach");
    }

    @Test
    void testGetAllProductsWithNoResults() throws SQLException {
        when(productRepository.findAllProducts(testUserId, null, null)).thenReturn(List.of());
        List<Map<String, Object>> actualProducts = productService.getAllProducts(testUserId, null, null);
        assertNotNull(actualProducts);
        assertTrue(actualProducts.isEmpty());
        verify(productRepository).findAllProducts(testUserId, null, null);
    }

    @Test
    void testGetProductById() throws SQLException {
        Map<String, Object> expectedProduct = Map.of("userProductId", testProductId, "productName", "Coffee Maker", "brand", "Test Brand", "modelNumber", "CM-100", "upc", "012345678901");
        when(productRepository.findProductById(testUserId, testProductId)).thenReturn(expectedProduct);
        assertEquals(expectedProduct, productService.getProductById(testUserId, testProductId));
        verify(productRepository).findProductById(testUserId, testProductId);
    }

    @Test
    void testGetProductByIdNotFound() throws SQLException {
        when(productRepository.findProductById(testUserId, testProductId)).thenReturn(null);
        assertNull(productService.getProductById(testUserId, testProductId));
        verify(productRepository).findProductById(testUserId, testProductId);
    }

    @Test
    void testCreateProductWithFailedRetrieval() throws SQLException {
        when(productRepository.createProduct(testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901")).thenReturn(testProductId);
        when(productRepository.findProductById(testUserId, testProductId)).thenReturn(null);
        SQLException exception = assertThrows(SQLException.class, () -> productService.createProduct(testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901"));
        assertEquals("Failed to retrieve newly created product.", exception.getMessage());
        verify(productRepository).createProduct(testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901");
        verify(productRepository).findProductById(testUserId, testProductId);
    }

    @Test
    void testUpdateProduct() throws SQLException {
        Map<String, Object> expectedProduct = Map.of("userProductId", testProductId, "productName", "Updated Coffee Maker", "brand", "Updated Brand", "modelNumber", "CM-200", "upc", "098765432109");
        assertUpdateProduct(expectedProduct,
                new String[] {"Updated Coffee Maker", "Updated Brand", "CM-200", "098765432109"},
                new String[] {"Updated Coffee Maker", "Updated Brand", "CM-200", "098765432109"});
    }

    @Test
    void testUpdateProductWithWhitespace() throws SQLException {
        Map<String, Object> expectedProduct = product("Updated Coffee Maker", null, "CM-200", "098765432109");
        assertUpdateProduct(expectedProduct,
                new String[] {"Updated Coffee Maker", null, "CM-200", "098765432109"},
                new String[] {"  Updated Coffee Maker  ", "", "  CM-200  ", "  098765432109  "});
    }

    @Test
    void testUpdateProductWithInvalidName() {
        assertInvalid("productName is required.", () -> productService.updateProduct(testUserId, testProductId, "", "Test Brand", "CM-200", "098765432109"));
    }

    @Test
    void testUpdateProductNotFound() throws SQLException {
        when(productRepository.updateProduct(testUserId, testProductId, "Updated Coffee Maker", "Test Brand", "CM-200", "098765432109")).thenReturn(false);
        assertNull(productService.updateProduct(testUserId, testProductId, "Updated Coffee Maker", "Test Brand", "CM-200", "098765432109"));
        verify(productRepository).updateProduct(testUserId, testProductId, "Updated Coffee Maker", "Test Brand", "CM-200", "098765432109");
        verify(productRepository, never()).findProductById(anyInt(), anyInt());
    }

    @Test
    void testDeleteProduct() throws SQLException {
        when(productRepository.deleteProduct(testUserId, testProductId)).thenReturn(true);
        assertTrue(productService.deleteProduct(testUserId, testProductId));
        verify(productRepository).deleteProduct(testUserId, testProductId);
    }

    @Test
    void testDeleteProductNotFound() throws SQLException {
        when(productRepository.deleteProduct(testUserId, testProductId)).thenReturn(false);
        assertFalse(productService.deleteProduct(testUserId, testProductId));
        verify(productRepository).deleteProduct(testUserId, testProductId);
    }

    @Test
    void testCreateProductDatabaseError() throws SQLException {
        when(productRepository.createProduct(testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901")).thenThrow(new SQLException("Database error."));
        SQLException exception = assertThrows(SQLException.class, () -> productService.createProduct(testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901"));
        assertEquals("Database error.", exception.getMessage());
        verify(productRepository).createProduct(testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901");
        verify(productRepository, never()).findProductById(anyInt(), anyInt());
    }
}