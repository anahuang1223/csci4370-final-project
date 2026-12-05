package com.dbfinalproject.repository;

import org.springframework.stereotype.Repository;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ReceiptRepository {
    private final DataSource dataSource;

    public ReceiptRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    // Create a receipt with PENDING status.
    public int createReceipt(int userId, String fileName) throws SQLException {
        String sql = """
            insert into Receipts (user_id, file_name)
            values (?, ?);
            """;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, userId);
            statement.setString(2, fileName);
            if (statement.executeUpdate() != 1) {
                throw new SQLException("Failed to create receipt.");
            }
            try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    return generatedKeys.getInt(1);
                }
            }
            throw new SQLException("Failed to retrieve generated receipt ID.");
        }
    }

    // Update the processing status of an owned receipt.
    public boolean updateReceiptStatus(int userId, int receiptId, String status) throws SQLException {
        if (!"PROCESSED".equals(status) && !"FAILED".equals(status)) {
            throw new IllegalArgumentException("Invalid processing status.");
        }
        String sql = """
            update Receipts
            set status = ?
            where receipt_id = ?
            and user_id = ?
            and status = 'PENDING';
            """;
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setInt(2, receiptId);
            statement.setInt(3, userId);
            return statement.executeUpdate() == 1;
        }
    }

    // Retrieve receipt history with optional status filtering.
    public List<Map<String, Object>> findAllReceipts(int userId, String status) throws SQLException {
        StringBuilder sql = new StringBuilder("""
            select receipt_id, file_name, status, uploaded_at
            from Receipts
            where user_id = ?
            """);
        boolean hasStatus = status != null && !status.isBlank();
        if (hasStatus) {
            sql.append(" and status = ?");
        }
        sql.append(" order by uploaded_at desc, receipt_id desc;");
        List<Map<String, Object>> receipts = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            statement.setInt(1, userId);
            if (hasStatus) {
                statement.setString(2, status);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    receipts.add(mapReceipt(resultSet));
                }
            }
        }
        return receipts;
    }

    // Retrieve an owned receipt.
    public Map<String, Object> findReceiptById(int userId, int receiptId) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            return findReceipt(connection, userId, receiptId, false);
        }
    }

    // Retrieve an owned receipt and its associated products.
    public Map<String, Object> findReceiptDetails(int userId, int receiptId) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            Map<String, Object> receipt = findReceipt(connection, userId, receiptId, false);
            if (receipt == null) {
                return null;
            }
            receipt.put("products", findReceiptProducts(connection, userId, receiptId));
            return receipt;
        }
    }

    // Save confirmed products and approve the receipt in one transaction.
    public Map<String, Object> confirmReceipt(int userId, int receiptId, List<Map<String, Object>> products) throws SQLException {
        String insertSql = """
            insert into User_Products
                (user_id, product_name, brand, model_number, upc, receipt_id)
            values (?, ?, ?, ?, ?, ?);
            """;
        String updateSql = """
            update Receipts
            set status = 'APPROVED'
            where receipt_id = ?
            and user_id = ?
            and status = 'PROCESSED';
            """;
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                // Lock the receipt to prevent duplicate confirmation.
                Map<String, Object> receipt = findReceipt(connection, userId, receiptId, true);
                if (receipt == null) {
                    connection.rollback();
                    return null;
                }
                if (!"PROCESSED".equals(receipt.get("status"))) {
                    connection.rollback();
                    return receipt;
                }
                if (products == null || products.isEmpty()) {
                    throw new IllegalArgumentException("At least one product is required.");
                }
                try (PreparedStatement statement = connection.prepareStatement(insertSql)) {
                    for (Map<String, Object> product : products) {
                        statement.setInt(1, userId);
                        statement.setString(2, (String) product.get("productName"));
                        statement.setString(3, (String) product.get("brand"));
                        statement.setString(4, (String) product.get("modelNumber"));
                        statement.setString(5, (String) product.get("upc"));
                        statement.setInt(6, receiptId);
                        if (statement.executeUpdate() != 1) {
                            throw new SQLException("Failed to save receipt product.");
                        }
                    }
                }
                try (PreparedStatement statement = connection.prepareStatement(updateSql)) {
                    statement.setInt(1, receiptId);
                    statement.setInt(2, userId);
                    if (statement.executeUpdate() != 1) {
                        throw new SQLException("Failed to approve receipt.");
                    }
                }
                Map<String, Object> confirmedReceipt = findReceipt(connection, userId, receiptId, false);
                confirmedReceipt.put("products", findReceiptProducts(connection, userId, receiptId));
                connection.commit();
                return confirmedReceipt;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    // Retrieve a receipt using an existing connection.
    private Map<String, Object> findReceipt(Connection connection, int userId, int receiptId, boolean lock) throws SQLException {
        String sql = """
            select receipt_id, file_name, status, uploaded_at
            from Receipts
            where receipt_id = ?
            and user_id = ?
            """;
        if (lock) {
            sql += " for update";
        }
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, receiptId);
            statement.setInt(2, userId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return mapReceipt(resultSet);
                }
            }
        }
        return null;
    }

    // Retrieve products associated with an owned receipt.
    private List<Map<String, Object>> findReceiptProducts(Connection connection, int userId, int receiptId) throws SQLException {
        String sql = """
            select p.user_product_id, p.product_name,
                   p.brand, p.model_number, p.upc, p.added_at
            from User_Products p
            join Receipts r on p.receipt_id = r.receipt_id
            where r.receipt_id = ?
            and r.user_id = ?
            and p.user_id = r.user_id
            order by p.user_product_id;
            """;
        List<Map<String, Object>> products = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, receiptId);
            statement.setInt(2, userId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    products.add(mapProduct(resultSet));
                }
            }
        }
        return products;
    }

    private Map<String, Object> mapReceipt(ResultSet resultSet) throws SQLException {
        Map<String, Object> receipt = new LinkedHashMap<>();
        receipt.put("receiptId", resultSet.getInt("receipt_id"));
        receipt.put("fileName", resultSet.getString("file_name"));
        receipt.put("status", resultSet.getString("status"));
        receipt.put("uploadedAt", resultSet.getTimestamp("uploaded_at").toLocalDateTime());
        return receipt;
    }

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
}