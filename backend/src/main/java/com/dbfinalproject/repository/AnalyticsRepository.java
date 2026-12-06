package com.dbfinalproject.repository;

import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class AnalyticsRepository {

    private final DataSource dataSource;

    // Constructor
    public AnalyticsRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Retrieves the total number of products belonging to a user.
     */
    public int getTotalProducts(int userId) throws SQLException {

        // Query: Gets the total number of products that the current user has
        String sql = 
        """
        select count(*) as total_products
        from User_Products
        where user_id = ?;
        """;

        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {

            // Set userId
            statement.setInt(1, userId);

            // Retrieves the total number of products
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getInt("total_products");
                }
            }
        }

        // Returns 0 in case it returns no rows for some reason
        return 0;
    }

    /**
     * Gets the number of products that have a recall match.
     */
    public int getMatchedProducts(int userId) throws SQLException {

        // Query: Gets the total number of all products of a user that have at least one recall match
        String sql =
        """
        select count(distinct up.user_product_id) as matched_products
        from User_Products up
        join Recall_Matches rm on up.user_product_id = rm.user_product_id
        where up.user_id = ?;
        """;

        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {

            // Set userId
            statement.setInt(1, userId);

            // Retrieves the number of distinct matched products
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getInt("matched_products");
                }
            }
        }

        return 0;
    }

    /**
     * Retrieves the total number of recall matches associated with a user's products.
     */
    public int getTotalMatches(int userId) throws SQLException {

        // Query: Gets the total number of recall matches that are associated with the current user's products
        String sql =
        """
        select count(*) as total_matches
        from User_Products up
        join Recall_Matches rm on up.user_product_id = rm.user_product_id
        where up.user_id = ?;
        """;

        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, userId);

            // Retrieves the total number of recall matches
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getInt("total_matches");
                }
            }
        }

        return 0;
    }

    /**
     * Retrieves the total number of new recall alerts associated with a user's products.
     */
    public int getNewAlerts(int userId) throws SQLException {

        // Query: Gets the number of "new" recall matches associated with the current user's products
        String sql =
        """
        select count(*) as new_alerts
        from User_Products up
        join Recall_Matches rm on up.user_product_id = rm.user_product_id
        where up.user_id = ?
        and rm.status = 'NEW';
        """;

        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, userId);

            // Retrieves the total number of new alerts
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getInt("new_alerts");
                }
            }
        }

        return 0;
    }

    /**
     * Retrieves the total count of products, grouping them by their brand.
     */
    public List<Map<String, Object>> getProductsByBrand(int userId) throws SQLException {

        // Query: Gets user's products and groups them by brand. Also gets number of products per brand.
        String sql =
        """
        select brand, count(*) as product_count
        from User_Products
        where user_id = ?
        group by brand
        order by product_count desc, brand asc;
        """;

        // Storing them in a list of Maps
        List<Map<String, Object>> productsByBrand = new ArrayList<>();

        try (Connection connection = dataSource.getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, userId);

            // Retrieves each brand and its product count
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {

                    String brand = resultSet.getString("brand");

                    // If a product doesn't have a brand, it'll go in the "Unknown" group
                    if (brand == null) {
                        brand = "Unknown";
                    }

                    Map<String, Object> brandGroup = new LinkedHashMap<>();

                    brandGroup.put("brand", brand);
                    brandGroup.put("count", resultSet.getInt("product_count"));

                    productsByBrand.add(brandGroup);
                }
            }
        }

        return productsByBrand;
    }
    
}