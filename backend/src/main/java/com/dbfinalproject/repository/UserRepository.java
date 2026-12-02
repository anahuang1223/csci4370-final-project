package com.dbfinalproject.repository;

import com.dbfinalproject.model.User;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public class UserRepository {

    private final DataSource dataSource;

    public UserRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public int insertUser(String email, String passwordHash, String username) throws SQLException {
        String sql = "INSERT INTO Users (email, password, username) VALUES (?, ?, ?)";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, email);
            stmt.setString(2, passwordHash);
            stmt.setString(3, username);

            int affectedRows = stmt.executeUpdate();
            if (affectedRows != 1) {
                throw new SQLException("Inserting user failed, affected rows: " + affectedRows);
            }

            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
                throw new SQLException("Inserting user failed, no generated user_id returned.");
            }
        }
    }

    public Optional<User> findByEmail(String email) throws SQLException {
        String sql = "SELECT user_id, email, password, username, created_at FROM Users WHERE email = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    public Optional<User> findById(int userId) throws SQLException {
        String sql = "SELECT user_id, email, password, username, created_at FROM Users WHERE user_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    public boolean updateProfile(int userId, String email, String username) throws SQLException {
        String sql = "UPDATE Users SET email = ?, username = ? WHERE user_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email);
            stmt.setString(2, username);
            stmt.setInt(3, userId);
            return stmt.executeUpdate() == 1;
        }
    }

    public boolean updatePassword(int userId, String newPasswordHash) throws SQLException {
        String sql = "UPDATE Users SET password = ? WHERE user_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, newPasswordHash);
            stmt.setInt(2, userId);
            return stmt.executeUpdate() == 1;
        }
    }

    public boolean deleteAccountTransaction(int userId) throws SQLException {
        String deleteMatchesSql = """
            DELETE rm FROM Recall_Matches rm
            INNER JOIN User_Products up ON rm.user_product_id = up.user_product_id
            WHERE up.user_id = ?
            """;
        String deleteProductsSql = "DELETE FROM User_Products WHERE user_id = ?";
        String deleteReceiptsSql = "DELETE FROM Receipts WHERE user_id = ?";
        String deleteUserSql = "DELETE FROM Users WHERE user_id = ?";

        try (Connection conn = dataSource.getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement stmtMatches = conn.prepareStatement(deleteMatchesSql);
                     PreparedStatement stmtProducts = conn.prepareStatement(deleteProductsSql);
                     PreparedStatement stmtReceipts = conn.prepareStatement(deleteReceiptsSql);
                     PreparedStatement stmtUser = conn.prepareStatement(deleteUserSql)) {

                    stmtMatches.setInt(1, userId);
                    stmtMatches.executeUpdate();

                    stmtProducts.setInt(1, userId);
                    stmtProducts.executeUpdate();

                    stmtReceipts.setInt(1, userId);
                    stmtReceipts.executeUpdate();

                    stmtUser.setInt(1, userId);
                    int deletedUsers = stmtUser.executeUpdate();

                    if (deletedUsers != 1) {
                        conn.rollback();
                        return false;
                    }

                    conn.commit();
                    return true;
                }
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(previousAutoCommit);
            }
        }
    }

    private User mapRow(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("created_at");
        LocalDateTime createdAt;

         if (ts != null) {
            createdAt = ts.toLocalDateTime();
        } else {
            createdAt = null;
        }

        return new User(
            rs.getInt("user_id"),
            rs.getString("email"),
            rs.getString("password"),
            rs.getString("username"),
            createdAt
        );
    }
}
