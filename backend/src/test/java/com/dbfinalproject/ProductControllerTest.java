package com.dbfinalproject;

import com.dbfinalproject.controller.ProductController;
import com.dbfinalproject.controller.GlobalExceptionHandler;
import com.dbfinalproject.security.SessionAuthHelper;
import com.dbfinalproject.service.ProductService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProductControllerTest {

    private ProductService productService;
    private MockMvc mockMvc;
    private MockHttpSession session;

    private final int testUserId = 1;
    private final int testProductId = 10;

    private final String productJson = 
    """
    {"productName":"Coffee Maker","brand":"Hamilton Beach",
        "modelNumber":"CM-100","upc":"012345678901"}
    """;

    @BeforeEach
    void setUp() {
        productService = mock(ProductService.class);
        ProductController productController = new ProductController(productService, new SessionAuthHelper());
        mockMvc = MockMvcBuilders.standaloneSetup(productController).setControllerAdvice(new GlobalExceptionHandler()).build();
        session = new MockHttpSession();
        session.setAttribute(SessionAuthHelper.SESSION_USER_ID, testUserId);
    }

    private Map<String, Object> createTestProduct() {
        return createTestProduct("Coffee Maker", "Hamilton Beach", "CM-100", "012345678901");
    }

    private Map<String, Object> createTestProduct(String name, String brand, String model, String upc) {
        Map<String, Object> product = new LinkedHashMap<>();
        product.put("userProductId", testProductId);
        product.put("productName", name);
        product.put("brand", brand);
        product.put("modelNumber", model);
        product.put("upc", upc);
        product.put("addedAt", "2026-12-01T12:00:00");
        return product;
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    // GET /api/products
    @Test void testGetAllProducts() throws Exception {
        when(productService.getAllProducts(testUserId, null, null)).thenReturn(List.of(createTestProduct()));
        mockMvc.perform(get("/api/products").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userProductId").value(testProductId))
                .andExpect(jsonPath("$[0].productName").value("Coffee Maker"));
        verify(productService).getAllProducts(testUserId, null, null);
    }

    @Test void testSearchProducts() throws Exception {
        when(productService.getAllProducts(testUserId, "coffee", null)).thenReturn(List.of(createTestProduct()));
        mockMvc.perform(get("/api/products").session(session).param("q", "coffee")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productName").value("Coffee Maker"));
        verify(productService).getAllProducts(testUserId, "coffee", null);
    }

    @Test void testBrandFilter() throws Exception {
        when(productService.getAllProducts(testUserId, null, "Hamilton Beach")).thenReturn(List.of(createTestProduct()));
        mockMvc.perform(get("/api/products").session(session).param("brand", "Hamilton Beach")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].brand").value("Hamilton Beach"));
        verify(productService).getAllProducts(testUserId, null, "Hamilton Beach");
    }

    @Test void testCombinedFilters() throws Exception {
        when(productService.getAllProducts(testUserId, "coffee", "Hamilton Beach")).thenReturn(List.of(createTestProduct()));
        mockMvc.perform(get("/api/products").session(session).param("q", "coffee").param("brand", "Hamilton Beach")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        verify(productService).getAllProducts(testUserId, "coffee", "Hamilton Beach");
    }

    @Test void testGetAllProductsWithNoResults() throws Exception {
        when(productService.getAllProducts(testUserId, null, null)).thenReturn(List.of());
        mockMvc.perform(get("/api/products").session(session)).andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    // GET /api/products/{id}
    @Test void testGetProductById() throws Exception {
        when(productService.getProductById(testUserId, testProductId)).thenReturn(createTestProduct());
        mockMvc.perform(get("/api/products/{id}", testProductId).session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.userProductId").value(testProductId))
                .andExpect(jsonPath("$.productName").value("Coffee Maker"))
                .andExpect(jsonPath("$.brand").value("Hamilton Beach"))
                .andExpect(jsonPath("$.modelNumber").value("CM-100"))
                .andExpect(jsonPath("$.upc").value("012345678901"))
                .andExpect(jsonPath("$.addedAt").value("2026-12-01T12:00:00"));
        verify(productService).getProductById(testUserId, testProductId);
    }

    @Test void testGetProductNotFound() throws Exception {
        when(productService.getProductById(testUserId, testProductId)).thenReturn(null);
        mockMvc.perform(get("/api/products/{id}", testProductId).session(session)).andExpect(status().isNotFound());
        verify(productService).getProductById(testUserId, testProductId);
    }

    @Test void testInvalidProductId() throws Exception {
        mockMvc.perform(get("/api/products/abc").session(session)).andExpect(status().isBadRequest());
        verifyNoInteractions(productService);
    }

    // POST /api/products
    @Test void testCreateProduct() throws Exception {
        when(productService.createProduct(testUserId, "Coffee Maker", "Hamilton Beach", "CM-100", "012345678901")).thenReturn(createTestProduct());
        mockMvc.perform(json(post("/api/products").session(session), productJson)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.userProductId").value(testProductId))
                .andExpect(jsonPath("$.productName").value("Coffee Maker"))
                .andExpect(jsonPath("$.upc").value("012345678901"));
        verify(productService).createProduct(testUserId, "Coffee Maker", "Hamilton Beach", "CM-100", "012345678901");
    }

    @Test void testCreateProductWithMissingOptionalAttributes() throws Exception {
        Map<String, Object> product = createTestProduct("Coffee Maker", null, null, null);
        when(productService.createProduct(testUserId, "Coffee Maker", null, null, null)).thenReturn(product);
        mockMvc.perform(json(post("/api/products").session(session), "{\"productName\":\"Coffee Maker\"}")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.productName").value("Coffee Maker"));
        verify(productService).createProduct(testUserId, "Coffee Maker", null, null, null);
    }

    @Test void testCreateProductWithMissingName() throws Exception {
        when(productService.createProduct(testUserId, null, null, null, null)).thenThrow(new IllegalArgumentException("productName is required."));
        mockMvc.perform(json(post("/api/products").session(session), "{}")).andExpect(status().isBadRequest());
        verify(productService).createProduct(testUserId, null, null, null, null);
    }

    @Test void testCreateProductWithInvalidAttributeType() throws Exception {
        mockMvc.perform(json(post("/api/products").session(session), "{\"productName\":\"Coffee Maker\",\"upc\":12345}")).andExpect(status().isBadRequest());
        verifyNoInteractions(productService);
    }

    @Test void testCreateProductWithMalformedJson() throws Exception {
        mockMvc.perform(json(post("/api/products").session(session), "{")).andExpect(status().isBadRequest());
        verifyNoInteractions(productService);
    }

    @Test void testCreateProductUsesSessionUserId() throws Exception {
        when(productService.createProduct(testUserId, "Coffee Maker", null, null, null)).thenReturn(createTestProduct());
        mockMvc.perform(json(post("/api/products").session(session), "{\"productName\":\"Coffee Maker\",\"userId\":999}")).andExpect(status().isCreated());
        verify(productService).createProduct(testUserId, "Coffee Maker", null, null, null);
        verifyNoMoreInteractions(productService);
    }

    // PUT /api/products/{id}
    @Test void testUpdateProduct() throws Exception {
        Map<String, Object> product = createTestProduct("Updated Coffee Maker", null, null, null);
        when(productService.updateProduct(testUserId, testProductId, "Updated Coffee Maker", null, null, null)).thenReturn(product);
        mockMvc.perform(json(put("/api/products/{id}", testProductId).session(session), "{\"productName\":\"Updated Coffee Maker\"}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.productName").value("Updated Coffee Maker"));
        verify(productService).updateProduct(testUserId, testProductId, "Updated Coffee Maker", null, null, null);
    }

    @Test void testUpdateProductNotFound() throws Exception {
        when(productService.updateProduct(testUserId, testProductId, "Coffee Maker", "Hamilton Beach", "CM-100",
                "012345678901")).thenReturn(null);
        mockMvc.perform(json(put("/api/products/{id}", testProductId).session(session), productJson)).andExpect(status().isNotFound());
        verify(productService).updateProduct(testUserId, testProductId, "Coffee Maker", "Hamilton Beach", "CM-100",
                "012345678901");
    }

    @Test void testUpdateProductWithInvalidName() throws Exception {
        when(productService.updateProduct(testUserId, testProductId, "", null, null, null)).thenThrow(new IllegalArgumentException("productName is required."));
        mockMvc.perform(json(put("/api/products/{id}", testProductId).session(session), "{\"productName\":\"\"}")).andExpect(status().isBadRequest());
        verify(productService).updateProduct(testUserId, testProductId, "", null, null, null);
    }

    @Test void testUpdateProductWithInvalidAttributeType() throws Exception {
        mockMvc.perform(json(put("/api/products/{id}", testProductId).session(session), "{\"productName\":\"Coffee Maker\",\"brand\":true}")).andExpect(status().isBadRequest());
        verifyNoInteractions(productService);
    }

    // DELETE /api/products/{id}
    @Test void testDeleteProduct() throws Exception {
        when(productService.deleteProduct(testUserId, testProductId)).thenReturn(true);
        mockMvc.perform(delete("/api/products/{id}", testProductId).session(session)).andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(productService).deleteProduct(testUserId, testProductId);
    }

    @Test void testDeleteProductNotFound() throws Exception {
        when(productService.deleteProduct(testUserId, testProductId)).thenReturn(false);
        mockMvc.perform(delete("/api/products/{id}", testProductId).session(session)).andExpect(status().isNotFound());
        verify(productService).deleteProduct(testUserId, testProductId);
    }

    private void assertUnauthorized(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request).andExpect(status().isUnauthorized());
        verifyNoInteractions(productService);
    }

    // Authentication tests
    @Test void testGetAllProductsWithoutAuthentication() throws Exception {
        assertUnauthorized(get("/api/products"));
    }

    @Test void testGetProductWithoutAuthentication() throws Exception {
        assertUnauthorized(get("/api/products/{id}", testProductId));
    }

    @Test void testCreateProductWithoutAuthentication() throws Exception {
        assertUnauthorized(json(post("/api/products"), productJson));
    }

    @Test void testUpdateProductWithoutAuthentication() throws Exception {
        assertUnauthorized(json(put("/api/products/{id}", testProductId), productJson));
    }

    @Test void testDeleteProductWithoutAuthentication() throws Exception {
        assertUnauthorized(delete("/api/products/{id}", testProductId));
    }

    @Test void testInvalidSessionUserIdType() throws Exception {
        session.setAttribute(SessionAuthHelper.SESSION_USER_ID, "1");
        assertUnauthorized(get("/api/products").session(session));
    }
}