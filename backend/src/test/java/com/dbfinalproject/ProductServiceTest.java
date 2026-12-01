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

    private final int testUserId = 1;
    private final int testProductId = 10;

    @BeforeEach
    void setUp() {
        productRepository = mock(ProductRepository.class);
        productService = new ProductService(productRepository);
    }

    @Test
    void testCreateProductWithNullName() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> productService.createProduct(
                        testUserId, null, "Test Brand", "CM-100", "012345678901"));

        assertEquals("productName is required.", exception.getMessage());

        verifyNoInteractions(productRepository);
    }

    @Test
    void testCreateProductWithEmptyName() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> productService.createProduct(
                        testUserId, "", "Test Brand", "CM-100", "012345678901"));

        assertEquals("productName is required.", exception.getMessage());

        verifyNoInteractions(productRepository);
    }

    @Test
    void testCreateProductWithBlankName() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> productService.createProduct(
                        testUserId, "   ", "Test Brand", "CM-100", "012345678901"));

        assertEquals("productName is required.", exception.getMessage());

        verifyNoInteractions(productRepository);
    }

    @Test
    void testCreateProductWithLongName() {
        String longName = "A".repeat(501);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> productService.createProduct(
                        testUserId, longName, "Test Brand", "CM-100", "012345678901"));

        assertEquals(
                "productName cannot exceed 500 characters.",
                exception.getMessage());

        verifyNoInteractions(productRepository);
    }

    @Test
    void testCreateProductWithLongBrand() {
        String longBrand = "A".repeat(256);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> productService.createProduct(
                        testUserId, "Coffee Maker", longBrand, "CM-100", "012345678901"));

        assertEquals(
                "brand cannot exceed 255 characters.",
                exception.getMessage());

        verifyNoInteractions(productRepository);
    }

    @Test
    void testCreateProductWithLongModelNumber() {
        String longModelNumber = "A".repeat(256);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> productService.createProduct(
                        testUserId, "Coffee Maker", "Test Brand", longModelNumber, "012345678901"));

        assertEquals(
                "modelNumber cannot exceed 255 characters.",
                exception.getMessage());

        verifyNoInteractions(productRepository);
    }

    @Test
    void testCreateProductWithLongUpc() {
        String longUpc = "1".repeat(33);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> productService.createProduct(
                        testUserId, "Coffee Maker", "Test Brand", "CM-100", longUpc));

        assertEquals(
                "upc cannot exceed 32 characters.",
                exception.getMessage());

        verifyNoInteractions(productRepository);
    }

    @Test
    void testCreateProductWithMaximumLengthAttributes() throws SQLException {
        String productName = "A".repeat(500);
        String brand = "B".repeat(255);
        String modelNumber = "M".repeat(255);
        String upc = "1".repeat(32);

        Map<String, Object> expectedProduct = Map.of(
                "userProductId", testProductId,
                "productName", productName,
                "brand", brand,
                "modelNumber", modelNumber,
                "upc", upc);

        // Simulates successful product creation
        when(productRepository.createProduct(
                testUserId, productName, brand, modelNumber, upc)).thenReturn(testProductId);

        // Simulates retrieving the newly created product
        when(productRepository.findProductById(
                testUserId, testProductId)).thenReturn(expectedProduct);

        // Creates the product through the service
        Map<String, Object> actualProduct = productService.createProduct(
                testUserId, productName, brand, modelNumber, upc);

        assertEquals(expectedProduct, actualProduct);

        // Verifies that the repository methods were called
        verify(productRepository).createProduct(
                testUserId, productName, brand, modelNumber, upc);

        verify(productRepository).findProductById(
                testUserId, testProductId);
    }

    @Test
    void testCreateProductWithWhitespace() throws SQLException {
        Map<String, Object> expectedProduct = Map.of(
                "userProductId", testProductId,
                "productName", "Coffee Maker",
                "brand", "Test Brand",
                "modelNumber", "CM-100",
                "upc", "012345678901");

        when(productRepository.createProduct(
                testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901")).thenReturn(testProductId);

        when(productRepository.findProductById(
                testUserId, testProductId)).thenReturn(expectedProduct);

        // Creates a product with extra whitespace
        Map<String, Object> actualProduct = productService.createProduct(
                testUserId, "  Coffee Maker  ", "  Test Brand  ",
                "  CM-100  ", "  012345678901  ");

        assertEquals(expectedProduct, actualProduct);

        // Verifies that normalized attributes were passed to the repository
        verify(productRepository).createProduct(
                testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901");

        verify(productRepository).findProductById(
                testUserId, testProductId);
    }

    @Test
    void testCreateProductWithNullOptionalAttributes() throws SQLException {
        Map<String, Object> expectedProduct = new LinkedHashMap<>();
        expectedProduct.put("userProductId", testProductId);
        expectedProduct.put("productName", "Coffee Maker");
        expectedProduct.put("brand", null);
        expectedProduct.put("modelNumber", null);
        expectedProduct.put("upc", null);

        when(productRepository.createProduct(
                testUserId, "Coffee Maker", null, null, null)).thenReturn(testProductId);

        when(productRepository.findProductById(
                testUserId, testProductId)).thenReturn(expectedProduct);

        Map<String, Object> actualProduct = productService.createProduct(
                testUserId, "Coffee Maker", null, null, null);

        assertEquals(expectedProduct, actualProduct);

        verify(productRepository).createProduct(
                testUserId, "Coffee Maker", null, null, null);

        verify(productRepository).findProductById(
                testUserId, testProductId);
    }

    @Test
    void testCreateProductWithBlankOptionalAttributes() throws SQLException {
        Map<String, Object> expectedProduct = new LinkedHashMap<>();
        expectedProduct.put("userProductId", testProductId);
        expectedProduct.put("productName", "Coffee Maker");
        expectedProduct.put("brand", null);
        expectedProduct.put("modelNumber", null);
        expectedProduct.put("upc", null);

        when(productRepository.createProduct(
                testUserId, "Coffee Maker", null, null, null)).thenReturn(testProductId);

        when(productRepository.findProductById(
                testUserId, testProductId)).thenReturn(expectedProduct);

        Map<String, Object> actualProduct = productService.createProduct(
                testUserId, "Coffee Maker", "", "   ", "");

        assertEquals(expectedProduct, actualProduct);

        verify(productRepository).createProduct(
                testUserId, "Coffee Maker", null, null, null);

        verify(productRepository).findProductById(
                testUserId, testProductId);
    }

    @Test
    void testGetAllProducts() throws SQLException {
        List<Map<String, Object>> expectedProducts = List.of(
                Map.of(
                        "userProductId", testProductId,
                        "productName", "Coffee Maker"),
                Map.of(
                        "userProductId", 11,
                        "productName", "Blender"));

        when(productRepository.findAllProducts(
                testUserId, null, null)).thenReturn(expectedProducts);

        List<Map<String, Object>> actualProducts = productService.getAllProducts(testUserId, null, null);

        assertEquals(expectedProducts, actualProducts);

        verify(productRepository).findAllProducts(
                testUserId, null, null);
    }

    @Test
    void testGetAllProductsWithFilters() throws SQLException {
        List<Map<String, Object>> expectedProducts = List.of(
                Map.of(
                        "userProductId", testProductId,
                        "productName", "Coffee Maker",
                        "brand", "Hamilton Beach"));

        when(productRepository.findAllProducts(
                testUserId, "Coffee", "Hamilton Beach")).thenReturn(expectedProducts);

        List<Map<String, Object>> actualProducts = productService.getAllProducts(
                testUserId, "Coffee", "Hamilton Beach");

        assertEquals(expectedProducts, actualProducts);

        verify(productRepository).findAllProducts(
                testUserId, "Coffee", "Hamilton Beach");
    }

    @Test
    void testGetAllProductsWithNoResults() throws SQLException {
        when(productRepository.findAllProducts(
                testUserId, null, null)).thenReturn(List.of());

        List<Map<String, Object>> actualProducts = productService.getAllProducts(testUserId, null, null);

        assertNotNull(actualProducts);
        assertTrue(actualProducts.isEmpty());

        verify(productRepository).findAllProducts(
                testUserId, null, null);
    }

    @Test
    void testGetProductById() throws SQLException {
        Map<String, Object> expectedProduct = Map.of(
                "userProductId", testProductId,
                "productName", "Coffee Maker",
                "brand", "Test Brand",
                "modelNumber", "CM-100",
                "upc", "012345678901");

        when(productRepository.findProductById(
                testUserId, testProductId)).thenReturn(expectedProduct);

        Map<String, Object> actualProduct = productService.getProductById(testUserId, testProductId);

        assertEquals(expectedProduct, actualProduct);

        verify(productRepository).findProductById(
                testUserId, testProductId);
    }

    @Test
    void testGetProductByIdNotFound() throws SQLException {
        when(productRepository.findProductById(
                testUserId, testProductId)).thenReturn(null);

        Map<String, Object> actualProduct = productService.getProductById(testUserId, testProductId);

        assertNull(actualProduct);

        verify(productRepository).findProductById(
                testUserId, testProductId);
    }

    @Test
    void testCreateProductWithFailedRetrieval() throws SQLException {
        // Simulates successful product insertion
        when(productRepository.createProduct(
                testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901")).thenReturn(testProductId);

        // Simulates failed retrieval of the created product
        when(productRepository.findProductById(
                testUserId, testProductId)).thenReturn(null);

        SQLException exception = assertThrows(
                SQLException.class,
                () -> productService.createProduct(
                        testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901"));

        assertEquals(
                "Failed to retrieve newly created product.",
                exception.getMessage());

        verify(productRepository).createProduct(
                testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901");

        verify(productRepository).findProductById(
                testUserId, testProductId);
    }

    @Test
    void testUpdateProduct() throws SQLException {
        Map<String, Object> expectedProduct = Map.of(
                "userProductId", testProductId,
                "productName", "Updated Coffee Maker",
                "brand", "Updated Brand",
                "modelNumber", "CM-200",
                "upc", "098765432109");

        when(productRepository.updateProduct(
                testUserId, testProductId, "Updated Coffee Maker",
                "Updated Brand", "CM-200", "098765432109")).thenReturn(true);

        when(productRepository.findProductById(
                testUserId, testProductId)).thenReturn(expectedProduct);

        Map<String, Object> actualProduct = productService.updateProduct(
                testUserId, testProductId, "Updated Coffee Maker",
                "Updated Brand", "CM-200", "098765432109");

        assertEquals(expectedProduct, actualProduct);

        verify(productRepository).updateProduct(
                testUserId, testProductId, "Updated Coffee Maker",
                "Updated Brand", "CM-200", "098765432109");

        verify(productRepository).findProductById(
                testUserId, testProductId);
    }

    @Test
    void testUpdateProductWithWhitespace() throws SQLException {
        Map<String, Object> expectedProduct = new LinkedHashMap<>();
        expectedProduct.put("userProductId", testProductId);
        expectedProduct.put("productName", "Updated Coffee Maker");
        expectedProduct.put("brand", null);
        expectedProduct.put("modelNumber", "CM-200");
        expectedProduct.put("upc", "098765432109");

        when(productRepository.updateProduct(
                testUserId, testProductId, "Updated Coffee Maker",
                null, "CM-200", "098765432109")).thenReturn(true);

        when(productRepository.findProductById(
                testUserId, testProductId)).thenReturn(expectedProduct);

        Map<String, Object> actualProduct = productService.updateProduct(
                testUserId, testProductId, "  Updated Coffee Maker  ",
                "", "  CM-200  ", "  098765432109  ");

        assertEquals(expectedProduct, actualProduct);

        verify(productRepository).updateProduct(
                testUserId, testProductId, "Updated Coffee Maker",
                null, "CM-200", "098765432109");

        verify(productRepository).findProductById(
                testUserId, testProductId);
    }

    @Test
    void testUpdateProductWithInvalidName() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> productService.updateProduct(
                        testUserId, testProductId, "",
                        "Test Brand", "CM-200", "098765432109"));

        assertEquals("productName is required.", exception.getMessage());

        verifyNoInteractions(productRepository);
    }

    @Test
    void testUpdateProductNotFound() throws SQLException {
        when(productRepository.updateProduct(
                testUserId, testProductId, "Updated Coffee Maker",
                "Test Brand", "CM-200", "098765432109")).thenReturn(false);

        Map<String, Object> actualProduct = productService.updateProduct(
                testUserId, testProductId, "Updated Coffee Maker",
                "Test Brand", "CM-200", "098765432109");

        assertNull(actualProduct);

        verify(productRepository).updateProduct(
                testUserId, testProductId, "Updated Coffee Maker",
                "Test Brand", "CM-200", "098765432109");

        verify(productRepository, never()).findProductById(
                anyInt(), anyInt());
    }

    @Test
    void testDeleteProduct() throws SQLException {
        when(productRepository.deleteProduct(
                testUserId, testProductId)).thenReturn(true);

        boolean deleted = productService.deleteProduct(
                testUserId, testProductId);

        assertTrue(deleted);

        verify(productRepository).deleteProduct(
                testUserId, testProductId);
    }

    @Test
    void testDeleteProductNotFound() throws SQLException {
        when(productRepository.deleteProduct(
                testUserId, testProductId)).thenReturn(false);

        boolean deleted = productService.deleteProduct(
                testUserId, testProductId);

        assertFalse(deleted);

        verify(productRepository).deleteProduct(
                testUserId, testProductId);
    }

    @Test
    void testCreateProductDatabaseError() throws SQLException {
        when(productRepository.createProduct(
                testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901"))
                .thenThrow(new SQLException("Database error."));

        SQLException exception = assertThrows(
                SQLException.class,
                () -> productService.createProduct(
                        testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901"));

        assertEquals("Database error.", exception.getMessage());

        verify(productRepository).createProduct(
                testUserId, "Coffee Maker", "Test Brand", "CM-100", "012345678901");

        verify(productRepository, never()).findProductById(
                anyInt(), anyInt());
    }

    

}