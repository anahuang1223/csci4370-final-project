package com.dbfinalproject.controller;

import com.dbfinalproject.service.ProductService;

import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    // Constructor
    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /**
     * Retrieves the current user's ID from the session.
     *
     * @throws ResponseStatusException if the user is not authenticated
     */
    private int getAuthenticatedUserId(HttpSession session) {

        // Retrieves the user ID stored in the session
        Object userId = session.getAttribute("userId");

        // Rejects unauthenticated requests
        if (!(userId instanceof Integer)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required.");
        }

        return (Integer) userId;
    }

    /**
     * Retrieves a string attribute from the request body.
     *
     * @throws ResponseStatusException if the attribute is not a string
     */
    private String getStringAttribute(Map<String, Object> requestBody, String attributeName) {

        Object value = requestBody.get(attributeName);

        // Returns null if the attribute is missing or null
        if (value == null) {
            return null;
        }

        // Rejects attributes that aren't strings
        if (!(value instanceof String)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, attributeName + " must be a string.");
        }

        return (String) value;
    }

    /**
     * Retrieves all products belonging to the current user,
     * includes optional search and brand filters.
     *
     * @throws SQLException if a database access error occurs
     */
    @GetMapping
    public List<Map<String, Object>> getAllProducts(HttpSession session, 
        @RequestParam(value = "q", required = false) String q, @RequestParam(value = "brand", required = false) String brand) throws SQLException {

        // Retrieves the current user's ID
        int userId = getAuthenticatedUserId(session);

        // Retrieves the user's products
        return productService.getAllProducts(userId, q, brand);
    }

    /**
     * Retrieves a specific product belonging to the current user.
     *
     * @throws SQLException if a database access error occurs
     * @throws ResponseStatusException if the product is not found
     */
    @GetMapping("/{id}")
    public Map<String, Object> getProductById(HttpSession session, @PathVariable("id") int userProductId) throws SQLException {

        // Retrieves the current user's ID
        int userId = getAuthenticatedUserId(session);

        // Retrieves the requested product
        Map<String, Object> product = productService.getProductById(userId, userProductId);

        // Rejects requests for products that do not exist or belong to another user
        if (product == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found.");
        }

        return product;
    }

    /**
     * Creates a new product for the current user.
     *
     * @throws SQLException if a database access error occurs
     * @throws ResponseStatusException if a product attribute is invalid
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> createProduct(HttpSession session,
        @RequestBody Map<String, Object> requestBody) throws SQLException {

        // Retrieves the current user's ID
        int userId = getAuthenticatedUserId(session);

        // Retrieves product attributes from the request body
        String productName = getStringAttribute(requestBody, "productName");
        String brand = getStringAttribute(requestBody, "brand");
        String modelNumber = getStringAttribute(requestBody, "modelNumber");
        String upc = getStringAttribute(requestBody, "upc");

        try {

            // Creates the product
            Map<String, Object> product = productService.createProduct(userId, productName, brand, modelNumber, upc);

            // Returns the created product
            return ResponseEntity.status(HttpStatus.CREATED).body(product);

        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    /**
     * Updates a product belonging to the current user.
     *
     * @throws SQLException if a database access error occurs
     * @throws ResponseStatusException if a product attribute is invalid or the product is not found
     */
    @PutMapping("/{id}")
    public Map<String, Object> updateProduct(HttpSession session, 
        @PathVariable("id") int userProductId, @RequestBody Map<String, Object> requestBody) throws SQLException {

        // Retrieves the current user's ID
        int userId = getAuthenticatedUserId(session);

        // Retrieves product attributes from the request body
        String productName = getStringAttribute(requestBody, "productName");
        String brand = getStringAttribute(requestBody, "brand");
        String modelNumber = getStringAttribute(requestBody, "modelNumber");
        String upc = getStringAttribute(requestBody, "upc");

        try {

            // Updates the product
            Map<String, Object> product = productService.updateProduct(userId, userProductId, productName, brand, modelNumber, upc);

            // Rejects requests for products that don't exist or belong to a different user
            if (product == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found.");
            }

            // Returns updated product
            return product;

        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    /**
     * Deletes a product belonging to the current user.
     *
     * @throws SQLException if a database access error occurs
     * @throws ResponseStatusException if the product is not found
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(HttpSession session, @PathVariable("id") int userProductId) throws SQLException {

        // Retrieves the current user's ID
        int userId = getAuthenticatedUserId(session);

        // Deletes the product
        boolean deleted = productService.deleteProduct(userId, userProductId);

        // Rejects requests for products that don't exist or belong to a different user
        if (!deleted) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found.");
        }

        // Returns a successful response with no body
        return ResponseEntity.noContent().build();
    }

}