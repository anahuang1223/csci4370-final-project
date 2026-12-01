package com.dbfinalproject.repository;

import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Repository
public class ProductRepository {

    private final DataSource dataSource;

    // Constructor
    public ProductRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Retrieves products belonging to a particular user,
     * with optional search and brand filtering.
     *
     * @param userId the ID of the user who owns the products
     * @param q      optional search term
     * @param brand  optional brand filter
     * @return a list of matching product records
     * @throws SQLException if a database access error occurs
     */
    public List<Map<String, Object>> findAllProducts(int userId, String q, String brand) throws SQLException {

        // Query: Retrieves all products belonging to a particular user.

        StringBuilder sql = new StringBuilder(
        """
        select user_product_id, product_name, brand, model_number, upc, added_at
        from User_Products
        where user_id = ?
        """);

        boolean hasSearch = q != null && !q.isBlank();
        boolean hasBrand = brand != null && !brand.isBlank();

        // If there are search and brand filters, we add more to the query:
        
        if (hasSearch) {
            sql.append(
            """
            and (product_name like ? or brand like ?
            or model_number like ? or upc like ?)
            """);
        }

        if (hasBrand) {
            sql.append(" and brand = ?");
        }

        sql.append(" order by added_at desc, user_product_id desc;");

        List<Map<String, Object>> products = new ArrayList<>();

        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql.toString())) {

            int parameterIndex = 1;

            statement.setInt(parameterIndex++, userId);

            if (hasSearch) {
                String searchPattern = "%" + q.trim() + "%";

                statement.setString(parameterIndex++, searchPattern);
                statement.setString(parameterIndex++, searchPattern);
                statement.setString(parameterIndex++, searchPattern);
                statement.setString(parameterIndex++, searchPattern);
            }

            if (hasBrand) {
                statement.setString(parameterIndex++, brand.trim());
            }

            // Executes query
            try (ResultSet resultSet = statement.executeQuery()) {

                while (resultSet.next()) {
                    products.add(mapProduct(resultSet));
                }
            }
        }

        return products;
    }

    /**
     * Converts a row from result set into a product map.
     *
     * @param resultSet the current product result row
     * @return a map containing the product's attributes
     * @throws SQLException if a database access error occurs
     */
    private Map<String, Object> mapProduct(ResultSet resultSet) throws SQLException {

        Map<String, Object> product = new LinkedHashMap<>();

        product.put("userProductId", resultSet.getInt("user_product_id"));
        product.put("productName", resultSet.getString("product_name"));
        product.put("brand", resultSet.getString("brand"));
        product.put("modelNumber", resultSet.getString("model_number"));
        product.put("upc", resultSet.getString("upc"));
        product.put("addedAt", resultSet.getTimestamp("added_at").toLocalDateTime());

        return product;
    }

    /**
     * Retrieves a specific product belonging to a particular user.
     *
     * @param userId        the ID of the user who owns the product
     * @param userProductId the ID of the requested product
     * @return the product record, or null if not found
     * @throws SQLException if a database access error occurs
     */
    public Map<String, Object> findProductById(int userId, int userProductId) throws SQLException {

        // Query: Selects a specific product belonging to a specific user
        String sql = 
        """
        select user_product_id, product_name, brand, model_number, upc, added_at
        from User_Products
        where user_product_id = ?
        and user_id = ?;
        """;

        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, userProductId);
            statement.setInt(2, userId);
            
            // Executes query
            try (ResultSet resultSet = statement.executeQuery()) {

                if (resultSet.next()) {
                    return mapProduct(resultSet);
                }
            }
        }

        return null;
    }

    /**
     * Creates a new manually added product for a particular user.
     *
     * @param userId      the ID of the user who owns the product
     * @param productName the name of the product
     * @param brand       optional product brand
     * @param modelNumber optional product model number
     * @param upc         optional product UPC
     * @return the generated product ID
     * @throws SQLException if a database access error occurs
     */
    public int createProduct(int userId, String productName, String brand, String modelNumber, String upc)
            throws SQLException {

        // Query: Creates a new user product (manually)
        String sql = 
        """
        insert into User_Products (user_id, product_name, brand, model_number, upc)
        values (?, ?, ?, ?, ?);
        """;

        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            statement.setInt(1, userId);
            statement.setString(2, productName);
            statement.setString(3, brand);
            statement.setString(4, modelNumber);
            statement.setString(5, upc);
            
            // Executes query
            int rowsInserted = statement.executeUpdate();

            if (rowsInserted != 1) {
                throw new SQLException("Failed to create product.");
            }

            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {

                if (generatedKeys.next()) {
                    return generatedKeys.getInt(1);
                }
            }

            throw new SQLException("Failed to retrieve generated product ID.");
        }
    }

    /**
     * Updates a product belonging to a particular user and
     * clears existing recall matches if its attributes change.
     *
     * @param userId        the ID of the user who owns the product
     * @param userProductId the ID of the product to update
     * @param productName   the updated product name
     * @param brand         the updated product brand
     * @param modelNumber   the updated model number
     * @param upc           the updated UPC
     * @return true if the product exists and is owned by the user
     * @throws SQLException if a database access error occurs
     */
    public boolean updateProduct(int userId, int userProductId, String productName, String brand, String modelNumber, String upc) throws SQLException {
        
        // Query: Selects user_product and locks it to be updated
        String selectSql = 
        """
        select user_product_id, product_name, brand, model_number, upc, added_at
        from User_Products
        where user_product_id = ?
        and user_id = ?
        for update;
        """;
        
        // Query: Updates user_product
        String updateSql = 
        """
        update User_Products
        set product_name = ?, brand = ?, model_number = ?, upc = ?
        where user_product_id = ?
        and user_id = ?;
        """;
        
        // Query: Deletes existing recall matches associated with the user_product
        String deleteMatchesSql = "delete from Recall_Matches where user_product_id = ?;";
        

        try (Connection connection = dataSource.getConnection()) {

            // Begins a transaction so the product update and recall match
            // deletion are performed atomically.
            connection.setAutoCommit(false);

            try {
                Map<String, Object> existingProduct;

                // Retrieves and locks the existing product.
                try (PreparedStatement statement = connection.prepareStatement(selectSql)) {

                    statement.setInt(1, userProductId);
                    statement.setInt(2, userId);

                    // Executes query
                    try (ResultSet resultSet = statement.executeQuery()) {

                        if (!resultSet.next()) {
                            connection.rollback();
                            return false;
                        }

                        existingProduct = mapProduct(resultSet);
                    }
                }

                // Determines whether any editable attributes changed
                boolean hasChanges = !Objects.equals(existingProduct.get("productName"), productName)
                    || !Objects.equals(existingProduct.get("brand"), brand)
                    || !Objects.equals(existingProduct.get("modelNumber"), modelNumber)
                    || !Objects.equals(existingProduct.get("upc"), upc);

                if (hasChanges) {

                    // Updates the product
                    try (PreparedStatement statement = connection.prepareStatement(updateSql)) {
                        statement.setString(1, productName);
                        statement.setString(2, brand);
                        statement.setString(3, modelNumber);
                        statement.setString(4, upc);
                        statement.setInt(5, userProductId);
                        statement.setInt(6, userId);

                        statement.executeUpdate();
                    }

                    // Deletes outdated recall matches
                    try (PreparedStatement statement = connection.prepareStatement(deleteMatchesSql)) {
                        statement.setInt(1, userProductId);
                        statement.executeUpdate();
                    }
                }
                // Commits the transaction after all operations succeed.
                connection.commit();
                return true;

            } catch (SQLException | RuntimeException e) {
                // Rolls back the transaction if an error occurs.
                connection.rollback();
                throw e;
            }
        }
    }

    /**
     * Deletes a product belonging to a particular user.
     *
     * @param userId the ID of the user who owns the product
     * @param userProductId the ID of the product to delete
     * @return true if the product was deleted, false otherwise
     * @throws SQLException if a database access error occurs
     */
    public boolean deleteProduct(int userId, int userProductId) throws SQLException {

        // Query: Deletes a user product
        String sql = 
        """
        delete from User_Products
        where user_product_id = ?
        and user_id = ?;
        """;

        try (Connection connection = dataSource.getConnection();
            PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, userProductId);
            statement.setInt(2, userId);
            
            // Executes delete query
            int rowsDeleted = statement.executeUpdate();

            return rowsDeleted == 1;
        }
    }

}
