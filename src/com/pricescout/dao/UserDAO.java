package com.pricescout.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import com.pricescout.model.User;
import com.pricescout.util.PasswordUtil;

/** All user queries use PreparedStatement parameters, so input can't inject SQL. */
public class UserDAO {

    /** Returns the user if the email/password pair is valid, otherwise null. */
    public User authenticate(String email, String password) throws SQLException {
        String sql = "SELECT user_id, name, email, password_hash, role, account_status FROM users WHERE email = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    PasswordUtil.hash(password); // same work either way, so timing doesn't reveal which emails exist
                    return null;
                }
                if (!"CLEAN".equals(rs.getString("account_status"))) {
                    PasswordUtil.hash(password);
                    return null;
                }
                if (!PasswordUtil.verify(password, rs.getString("password_hash"))) {
                    return null;
                }
                return new User(rs.getInt("user_id"), rs.getString("name"),
                                rs.getString("email"), rs.getString("role"));
            }
        }
    }

    public boolean isAccountClean(int userId) throws SQLException {
        String sql = "SELECT account_status FROM users WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && "CLEAN".equals(rs.getString("account_status"));
            }
        }
    }

    public boolean emailExists(String email) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE email = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Creates a CUSTOMER and their cart (Cart is 1:1 with Users) in one transaction. */
    public User register(String name, String email, String password) throws SQLException {
        String hash = PasswordUtil.hash(password);
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                int userId;
                String insertUser = "INSERT INTO users (name, email, password_hash, role, account_status) " +
                                    "VALUES (?, ?, ?, 'CUSTOMER', 'CLEAN')";
                try (PreparedStatement stmt = conn.prepareStatement(insertUser, Statement.RETURN_GENERATED_KEYS)) {
                    stmt.setString(1, name);
                    stmt.setString(2, email);
                    stmt.setString(3, hash);
                    stmt.executeUpdate();
                    try (ResultSet keys = stmt.getGeneratedKeys()) {
                        keys.next();
                        userId = keys.getInt(1);
                    }
                }
                try (PreparedStatement stmt = conn.prepareStatement("INSERT INTO cart (user_id) VALUES (?)")) {
                    stmt.setInt(1, userId);
                    stmt.executeUpdate();
                }
                conn.commit();
                return new User(userId, name, email, "CUSTOMER");
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    // ===== Account Management (a user editing their own row) =====

    /** Stored password hash for a user, or null if the user doesn't exist. */
    public String getPasswordHash(int userId) throws SQLException {
        String sql = "SELECT password_hash FROM users WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    /** True if some other account already uses this email. */
    public boolean emailTakenByOther(String email, int userId) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE email = ? AND user_id <> ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email);
            stmt.setInt(2, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean updateProfile(int userId, String name, String email) throws SQLException {
        String sql = "UPDATE users SET name = ?, email = ? WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, name);
            stmt.setString(2, email);
            stmt.setInt(3, userId);
            return stmt.executeUpdate() > 0;
        }
    }

    /** Hashes and stores a new password (salted, never plain text). */
    public boolean updatePassword(int userId, String newPassword) throws SQLException {
        String sql = "UPDATE users SET password_hash = ? WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, PasswordUtil.hash(newPassword));
            stmt.setInt(2, userId);
            return stmt.executeUpdate() > 0;
        }
    }
}
