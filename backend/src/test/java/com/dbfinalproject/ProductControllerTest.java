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

    private final String productJson = """
            {"productName":"Coffee Maker","brand":"Hamilton Beach",
             "modelNumber":"CM-100","upc":"012345678901"}
            """;

    @BeforeEach
    void setUp() {
        // Creates a mock product service
        productService = mock(ProductService.class);

        // Creates the controller using the mock service and shared authentication helper
        ProductController productController = new ProductController(productService, new SessionAuthHelper());

        // Sets up MockMvc for testing HTTP requests
        mockMvc = MockMvcBuilders.standaloneSetup(productController).setControllerAdvice(new GlobalExceptionHandler()).build();

        // Creates a simulated authenticated session
        session = new MockHttpSession();
        session.setAttribute(SessionAuthHelper.SESSION_USER_ID, testUserId);
    }

    // Creates an example product response
    private Map<String, Object> createTestProduct() {
        Map<String, Object> product = new LinkedHashMap<>();
        product.put("userProductId", testProductId);
        product.put("productName", "Coffee Maker");
        product.put("brand", "Hamilton Beach");
        product.put("modelNumber", "CM-100");
        product.put("upc", "012345678901");
        product.put("addedAt", "2026-12-01T12:00:00");
        return product;
    }

    // GET /api/products

    @Test
    void testGetAllProducts() throws Exception {
        when(productService.getAllProducts(testUserId, null, null))
                .thenReturn(List.of(createTestProduct()));

        mockMvc.perform(get("/api/products").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].userProductId").value(testProductId))
                .andExpect(jsonPath("$[0].productName").value("Coffee Maker"));

        verify(productService).getAllProducts(testUserId, null, null);
    }

    @Test
    void testSearchProducts() throws Exception {
        when(productService.getAllProducts(testUserId, "coffee", null))
                .thenReturn(List.of(createTestProduct()));

        mockMvc.perform(get("/api/products").session(session).param("q", "coffee"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].productName").value("Coffee Maker"));

        verify(productService).getAllProducts(testUserId, "coffee", null);
    }

    @Test
    void testBrandFilter() throws Exception {
        when(productService.getAllProducts(testUserId, null, "Hamilton Beach"))
                .thenReturn(List.of(createTestProduct()));

        mockMvc.perform(get("/api/products").session(session).param("brand", "Hamilton Beach"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].brand").value("Hamilton Beach"));

        verify(productService).getAllProducts(testUserId, null, "Hamilton Beach");
    }

    @Test
    void testCombinedFilters() throws Exception {
        when(productService.getAllProducts(testUserId, "coffee", "Hamilton Beach"))
                .thenReturn(List.of(createTestProduct()));

        mockMvc.perform(get("/api/products").session(session)
                .param("q", "coffee").param("brand", "Hamilton Beach"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        verify(productService).getAllProducts(testUserId, "coffee", "Hamilton Beach");
    }

    @Test
    void testGetAllProductsWithNoResults() throws Exception {
        when(productService.getAllProducts(testUserId, null, null)).thenReturn(List.of());

        mockMvc.perform(get("/api/products").session(session))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    // GET /api/products/{id}

    @Test
    void testGetProductById() throws Exception {
        when(productService.getProductById(testUserId, testProductId)).thenReturn(createTestProduct());

        mockMvc.perform(get("/api/products/{id}", testProductId).session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userProductId").value(testProductId))
                .andExpect(jsonPath("$.productName").value("Coffee Maker"))
                .andExpect(jsonPath("$.brand").value("Hamilton Beach"))
                .andExpect(jsonPath("$.modelNumber").value("CM-100"))
                .andExpect(jsonPath("$.upc").value("012345678901"))
                .andExpect(jsonPath("$.addedAt").value("2026-12-01T12:00:00"));

        verify(productService).getProductById(testUserId, testProductId);
    }

    @Test
    void testGetProductNotFound() throws Exception {
        when(productService.getProductById(testUserId, testProductId)).thenReturn(null);

        mockMvc.perform(get("/api/products/{id}", testProductId).session(session))
                .andExpect(status().isNotFound());

        verify(productService).getProductById(testUserId, testProductId);
    }

    @Test
    void testInvalidProductId() throws Exception {
        mockMvc.perform(get("/api/products/abc").session(session))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    // POST /api/products

    @Test
    void testCreateProduct() throws Exception {
        when(productService.createProduct(testUserId, "Coffee Maker", "Hamilton Beach", "CM-100", "012345678901"))
                .thenReturn(createTestProduct());

        mockMvc.perform(post("/api/products").session(session)
                .contentType(MediaType.APPLICATION_JSON).content(productJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userProductId").value(testProductId))
                .andExpect(jsonPath("$.productName").value("Coffee Maker"))
                .andExpect(jsonPath("$.upc").value("012345678901"));

        verify(productService).createProduct(testUserId, "Coffee Maker", "Hamilton Beach", "CM-100", "012345678901");
    }

    @Test
    void testCreateProductWithMissingOptionalAttributes() throws Exception {
        Map<String, Object> product = createTestProduct();
        product.put("brand", null);
        product.put("modelNumber", null);
        product.put("upc", null);
        when(productService.createProduct(testUserId, "Coffee Maker", null, null, null)).thenReturn(product);

        mockMvc.perform(post("/api/products").session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{\"productName\":\"Coffee Maker\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productName").value("Coffee Maker"));

        verify(productService).createProduct(testUserId, "Coffee Maker", null, null, null);
    }

    @Test
    void testCreateProductWithMissingName() throws Exception {
        when(productService.createProduct(testUserId, null, null, null, null))
                .thenThrow(new IllegalArgumentException("productName is required."));

        mockMvc.perform(post("/api/products").session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());

        verify(productService).createProduct(testUserId, null, null, null, null);
    }

    @Test
    void testCreateProductWithInvalidAttributeType() throws Exception {
        mockMvc.perform(post("/api/products").session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productName\":\"Coffee Maker\",\"upc\":12345}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    @Test
    void testCreateProductWithMalformedJson() throws Exception {
        mockMvc.perform(post("/api/products").session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    @Test
    void testCreateProductUsesSessionUserId() throws Exception {
        when(productService.createProduct(testUserId, "Coffee Maker", null, null, null))
                .thenReturn(createTestProduct());

        mockMvc.perform(post("/api/products").session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productName\":\"Coffee Maker\",\"userId\":999}"))
                .andExpect(status().isCreated());

        verify(productService).createProduct(testUserId, "Coffee Maker", null, null, null);
        verifyNoMoreInteractions(productService);
    }

    // PUT /api/products/{id}

    @Test
    void testUpdateProduct() throws Exception {
        Map<String, Object> product = createTestProduct();
        product.put("productName", "Updated Coffee Maker");
        product.put("brand", null);
        product.put("modelNumber", null);
        product.put("upc", null);
        when(productService.updateProduct(testUserId, testProductId, "Updated Coffee Maker", null, null, null))
                .thenReturn(product);

        mockMvc.perform(put("/api/products/{id}", testProductId).session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productName\":\"Updated Coffee Maker\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productName").value("Updated Coffee Maker"));

        verify(productService).updateProduct(testUserId, testProductId, "Updated Coffee Maker", null, null, null);
    }

    @Test
    void testUpdateProductNotFound() throws Exception {
        when(productService.updateProduct(testUserId, testProductId, "Coffee Maker", "Hamilton Beach", "CM-100",
                "012345678901"))
                .thenReturn(null);

        mockMvc.perform(put("/api/products/{id}", testProductId).session(session)
                .contentType(MediaType.APPLICATION_JSON).content(productJson))
                .andExpect(status().isNotFound());

        verify(productService).updateProduct(testUserId, testProductId, "Coffee Maker", "Hamilton Beach", "CM-100",
                "012345678901");
    }

    @Test
    void testUpdateProductWithInvalidName() throws Exception {
        when(productService.updateProduct(testUserId, testProductId, "", null, null, null))
                .thenThrow(new IllegalArgumentException("productName is required."));

        mockMvc.perform(put("/api/products/{id}", testProductId).session(session)
                .contentType(MediaType.APPLICATION_JSON).content("{\"productName\":\"\"}"))
                .andExpect(status().isBadRequest());

        verify(productService).updateProduct(testUserId, testProductId, "", null, null, null);
    }

    @Test
    void testUpdateProductWithInvalidAttributeType() throws Exception {
        mockMvc.perform(put("/api/products/{id}", testProductId).session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productName\":\"Coffee Maker\",\"brand\":true}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(productService);
    }

    // DELETE /api/products/{id}

    @Test
    void testDeleteProduct() throws Exception {
        when(productService.deleteProduct(testUserId, testProductId)).thenReturn(true);

        mockMvc.perform(delete("/api/products/{id}", testProductId).session(session))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(productService).deleteProduct(testUserId, testProductId);
    }

    @Test
    void testDeleteProductNotFound() throws Exception {
        when(productService.deleteProduct(testUserId, testProductId)).thenReturn(false);

        mockMvc.perform(delete("/api/products/{id}", testProductId).session(session))
                .andExpect(status().isNotFound());

        verify(productService).deleteProduct(testUserId, testProductId);
    }

    // Authentication tests

    @Test
    void testGetAllProductsWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/products")).andExpect(status().isUnauthorized());
        verifyNoInteractions(productService);
    }

    @Test
    void testGetProductWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/products/{id}", testProductId)).andExpect(status().isUnauthorized());
        verifyNoInteractions(productService);
    }

    @Test
    void testCreateProductWithoutAuthentication() throws Exception {
        mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(productJson))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(productService);
    }

    @Test
    void testUpdateProductWithoutAuthentication() throws Exception {
        mockMvc.perform(put("/api/products/{id}", testProductId)
                .contentType(MediaType.APPLICATION_JSON).content(productJson))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(productService);
    }

    @Test
    void testDeleteProductWithoutAuthentication() throws Exception {
        mockMvc.perform(delete("/api/products/{id}", testProductId)).andExpect(status().isUnauthorized());
        verifyNoInteractions(productService);
    }

    @Test
    void testInvalidSessionUserIdType() throws Exception {
        session.setAttribute(SessionAuthHelper.SESSION_USER_ID, "1");

        mockMvc.perform(get("/api/products").session(session)).andExpect(status().isUnauthorized());
        verifyNoInteractions(productService);
    }
}
