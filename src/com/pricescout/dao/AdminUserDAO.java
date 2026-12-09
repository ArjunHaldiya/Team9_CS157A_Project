package com.pricescout.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.pricescout.model.AdminUser;

public class AdminUserDAO {

    public List<AdminUser> listUsers() throws SQLException {
        List<AdminUser> users = new ArrayList<>();
        String sql = "SELECT user_id, name, email, role, account_status, created_at " +
                     "FROM users ORDER BY created_at DESC, user_id DESC";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                users.add(new AdminUser(rs.getInt("user_id"), rs.getString("name"),
                    rs.getString("email"), rs.getString("role"), rs.getString("account_status"),
                    rs.getTimestamp("created_at")));
            }
        }
        return users;
    }

    public boolean setSuspended(int userId, boolean suspended) throws SQLException {
                String sql = suspended
                        ? "UPDATE users SET account_status = 'SUSPENDED' " +
                            "WHERE user_id = ? AND account_status = 'CLEAN' AND role = 'CUSTOMER'"
                        : "UPDATE users SET account_status = 'CLEAN' " +
                            "WHERE user_id = ? AND account_status = 'SUSPENDED'";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
                        stmt.setInt(1, userId);
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean deleteUser(int userId) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement lock = conn.prepareStatement(
                    "SELECT user_id FROM users WHERE user_id = ? AND role = 'CUSTOMER' FOR UPDATE")) {
                    lock.setInt(1, userId);
                    try (ResultSet rs = lock.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                    }
                }
                deleteWhere(conn, "DELETE FROM price_alert WHERE user_id = ?", userId);
                // Resolve the cart first, then delete its items by cart_id (a JOIN on cart here would
                // conflict with the cart_item triggers that maintain cart.cart_size/total_cost).
                Integer cartId = null;
                try (PreparedStatement findCart = conn.prepareStatement("SELECT cart_id FROM cart WHERE user_id = ?")) {
                    findCart.setInt(1, userId);
                    try (ResultSet cartRs = findCart.executeQuery()) {
                        if (cartRs.next()) cartId = cartRs.getInt(1);
                    }
                }
                if (cartId != null) deleteWhere(conn, "DELETE FROM cart_item WHERE cart_id = ?", cartId);
                deleteWhere(conn, "DELETE FROM cart WHERE user_id = ?", userId);
                deleteWhere(conn, "DELETE FROM users WHERE user_id = ?", userId);
                conn.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    private static void deleteWhere(Connection conn, String sql, int userId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            stmt.executeUpdate();
        }
    }
}