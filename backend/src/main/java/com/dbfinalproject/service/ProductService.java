package com.dbfinalproject.service;

import com.dbfinalproject.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    // Constructor
    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Validates and strips a required string attribute.
     */
    private String validateRequiredString(String value, String fieldName, int maxLength) {

        // Rejects empty values
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }

        // Removes whitespace
        String strippedValue = value.strip();

        // Rejects values exceeding the max allowed length
        if (strippedValue.length() > maxLength) {
            throw new IllegalArgumentException(fieldName + " cannot exceed " + maxLength + " characters.");
        }

        return strippedValue;
    }

    /**
     * Validates and strips an optional string attribute.
     */
    private String validateOptionalString(String value, String fieldName, int maxLength) {

        // Converts empty values to null
        if (value == null || value.isBlank()) {
            return null;
        }

        // Removes whitespace
        String strippedValue = value.strip();

        // Rejects values exceeding the max allowed length
        if (strippedValue.length() > maxLength) {
            throw new IllegalArgumentException(fieldName + " cannot exceed " + maxLength + " characters.");
        }

        return strippedValue;
    }

    /**
     * Retrieves all products belonging to a user, with optional
     * search and brand filters.
     */
    public List<Map<String, Object>> getAllProducts(int userId, String q, String brand) throws SQLException {
        return productRepository.findAllProducts(userId, q, brand);
    }

    /**
     * Retrieves a specific product belonging to a user.
     */
    public Map<String, Object> getProductById(int userId, int userProductId) throws SQLException {
        return productRepository.findProductById(userId, userProductId);
    }

    /**
     * Creates a new product belonging to a user.
     */
    public Map<String, Object> createProduct(int userId, String productName, String brand, String modelNumber, String upc) throws SQLException {

        // Validates product attributes
        productName = validateRequiredString(productName, "productName", 500);
        brand = validateOptionalString(brand, "brand", 255);
        modelNumber = validateOptionalString(modelNumber, "modelNumber", 255);
        upc = validateOptionalString(upc, "upc", 32);

        // Creates the product and retrieves its generated ID
        int userProductId = productRepository.createProduct(userId, productName, brand, modelNumber, upc);

        // Retrieves the created product
        Map<String, Object> product = productRepository.findProductById(userId, userProductId);

        if (product == null) {
            throw new SQLException("Failed to retrieve newly created product.");
        }

        return product;
    }

    /**
     * Updates an existing product belonging to a user.
     */
    public Map<String, Object> updateProduct(int userId, int userProductId, String productName, String brand, String modelNumber, String upc) throws SQLException {

        // Validates product attributes
        productName = validateRequiredString(productName, "productName", 500);
        brand = validateOptionalString(brand, "brand", 255);
        modelNumber = validateOptionalString(modelNumber, "modelNumber", 255);
        upc = validateOptionalString(upc, "upc", 32);

        // Updates the product
        boolean updated = productRepository.updateProduct(userId, userProductId, productName, brand, modelNumber, upc);

        // Returns null if the product was not found or is not owned by the user
        if (!updated) {
            return null;
        }

        // Retrieves the updated product
        return productRepository.findProductById(userId, userProductId);
    }

    /**
     * Deletes an existing product belonging to a user.
     */
    public boolean deleteProduct(int userId, int userProductId) throws SQLException {
        return productRepository.deleteProduct(userId, userProductId);
    }
}
