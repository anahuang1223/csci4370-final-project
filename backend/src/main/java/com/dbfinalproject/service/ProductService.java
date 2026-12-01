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
     * Validates and normalizes a required string attribute.
     *
     * @param value     the attribute value
     * @param fieldName the name of the attribute
     * @param maxLength the maximum allowed length
     * @return the normalized attribute value
     * @throws IllegalArgumentException if the value is invalid
     */
    private String validateRequiredString(String value, String fieldName, int maxLength) {

        // Rejects empty values
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required.");
        }

        // Removes whitespace
        String normalizedValue = value.strip();

        // Rejects values exceeding the max allowed length
        if (normalizedValue.length() > maxLength) {
            throw new IllegalArgumentException(fieldName + " cannot exceed " + maxLength + " characters.");
        }

        return normalizedValue;
    }

    /**
     * Validates and normalizes an optional string attribute.
     *
     * @param value     the attribute value
     * @param fieldName the name of the attribute
     * @param maxLength the maximum allowed length
     * @return the normalized attribute value, or null if blank
     * @throws IllegalArgumentException if the value is invalid
     */
    private String validateOptionalString(String value, String fieldName, int maxLength) {

        // Converts empty values to null
        if (value == null || value.isBlank()) {
            return null;
        }

        // Removes whitespace
        String normalizedValue = value.strip();

        // Rejects values exceeding the max allowed length
        if (normalizedValue.length() > maxLength) {
            throw new IllegalArgumentException(fieldName + " cannot exceed " + maxLength + " characters.");
        }

        return normalizedValue;
    }

    /**
     * Retrieves all products belonging to a user, with optional
     * search and brand filters.
     *
     * @param userId the user's ID
     * @param q the optional search query
     * @param brand the optional brand filter
     * @return a list of matching products
     * @throws SQLException if a database access error occurs
     */
    public List<Map<String, Object>> getAllProducts(int userId, String q, String brand) throws SQLException {
        return productRepository.findAllProducts(userId, q, brand);
    }

    /**
     * Retrieves a specific product belonging to a user.
     *
     * @param userId the user's ID
     * @param userProductId the product's ID
     * @return the product, or null if not found or not owned by the user
     * @throws SQLException if a database access error occurs
     */
    public Map<String, Object> getProductById(int userId, int userProductId) throws SQLException {
        return productRepository.findProductById(userId, userProductId);
    }

    /**
     * Creates a new product belonging to a user.
     *
     * @param userId the user's ID
     * @param productName the product's name
     * @param brand the optional brand
     * @param modelNumber the optional model number
     * @param upc the optional UPC
     * @return the newly created product
     * @throws IllegalArgumentException if an attribute is invalid
     * @throws SQLException if a database access error occurs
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
     *
     * @param userId the user's ID
     * @param userProductId the product's ID
     * @param productName the updated product name
     * @param brand the optional updated brand
     * @param modelNumber the optional updated model number
     * @param upc the optional updated UPC
     * @return the updated product, or null if not found or not owned by the user
     * @throws IllegalArgumentException if an attribute is invalid
     * @throws SQLException if a database access error occurs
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
     *
     * @param userId the user's ID
     * @param userProductId the product's ID
     * @return true if deleted, or false if not found or not owned by the user
     * @throws SQLException if a database access error occurs
     */
    public boolean deleteProduct(int userId, int userProductId) throws SQLException {
        return productRepository.deleteProduct(userId, userProductId);
    }
}
