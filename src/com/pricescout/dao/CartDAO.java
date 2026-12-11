package com.pricescout.dao;

import java.math.BigDecimal;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.pricescout.model.CartItem;

/**
 * Cart data lives in the database (cart + cart_item), not the browser.
 * Every update/delete joins through cart.user_id so users can only touch their own items.
 */
public class CartDAO {

    public static final int MAX_QUANTITY = 99;

    private static final String CATEGORY_CASE =
        "CASE WHEN EXISTS (SELECT 1 FROM electronics e WHERE e.product_id = p.product_id) THEN 'Electronics' " +
        "     WHEN EXISTS (SELECT 1 FROM household h WHERE h.product_id = p.product_id) THEN 'Household' " +
        "     WHEN EXISTS (SELECT 1 FROM books b WHERE b.product_id = p.product_id) THEN 'Books' " +
        "     ELSE 'Other' END";

    /** Cart is 1:1 with users; create it on demand if a user somehow has none. */
    int getOrCreateCartId(Connection conn, int userId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("SELECT cart_id FROM cart WHERE user_id = ?")) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) return rs.getInt(1);
            }
        }
        try (PreparedStatement stmt = conn.prepareStatement("INSERT INTO cart (user_id) VALUES (?)",
                                                            PreparedStatement.RETURN_GENERATED_KEYS)) {
            stmt.setInt(1, userId);
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    /**
     * Adds a product from one store (e.g. "iPhone 15 from Best Buy") to the cart.
     * Adding the same listing again increases its quantity.
     * Returns a label like "iPhone 15 from Best Buy", or null if that listing doesn't exist.
     */
    public String addItem(int userId, int productId, String storeName, int quantity) throws SQLException {
        String findListing =
            "SELECT pl.listing_id, p.name, s.store_name FROM price_listing pl " +
            "JOIN products p ON p.product_id = pl.product_id " +
            "JOIN stores s ON s.store_id = pl.store_id " +
            "WHERE pl.product_id = ? AND s.store_name = ?";
        String upsert =
            "INSERT INTO cart_item (cart_id, listing_id, quantity) VALUES (?, ?, ?) AS new " +
            "ON DUPLICATE KEY UPDATE quantity = LEAST(cart_item.quantity + new.quantity, " + MAX_QUANTITY + ")";

        try (Connection conn = DBConnection.getConnection()) {
            int listingId;
            String label;
            try (PreparedStatement stmt = conn.prepareStatement(findListing)) {
                stmt.setInt(1, productId);
                stmt.setString(2, storeName);
                try (ResultSet rs = stmt.executeQuery()) {
                    if (!rs.next()) return null;
                    listingId = rs.getInt(1);
                    label = rs.getString(2) + " from " + rs.getString(3);
                }
            }
            int cartId = getOrCreateCartId(conn, userId);
            try (PreparedStatement stmt = conn.prepareStatement(upsert)) {
                stmt.setInt(1, cartId);
                stmt.setInt(2, listingId);
                stmt.setInt(3, quantity);
                stmt.executeUpdate();
            }
            refreshCart(conn, cartId);
            return label;
        }
    }

    public boolean updateQuantity(int userId, int itemId, int quantity) throws SQLException {
        // Look up the user's cart first, then update by cart_id (only their own items).
        try (Connection conn = DBConnection.getConnection()) {
            Integer cartId = findCartId(conn, userId);
            if (cartId == null) return false;
            try (PreparedStatement stmt = conn.prepareStatement(
                    "UPDATE cart_item SET quantity = ? WHERE cart_item_id = ? AND cart_id = ?")) {
                stmt.setInt(1, quantity);
                stmt.setInt(2, itemId);
                stmt.setInt(3, cartId);
                boolean changed = stmt.executeUpdate() > 0;
                refreshCart(conn, cartId);
                return changed;
            }
        }
    }

    public boolean removeItem(int userId, int itemId) throws SQLException {
        // Resolve the user's cart first, then delete by cart_id (only their own items).
        try (Connection conn = DBConnection.getConnection()) {
            Integer cartId = findCartId(conn, userId);
            if (cartId == null) return false;
            try (PreparedStatement stmt = conn.prepareStatement(
                    "DELETE FROM cart_item WHERE cart_item_id = ? AND cart_id = ?")) {
                stmt.setInt(1, itemId);
                stmt.setInt(2, cartId);
                boolean changed = stmt.executeUpdate() > 0;
                refreshCart(conn, cartId);
                return changed;
            }
        }
    }

    /** The user's cart id, or null if they have no cart. */
    private Integer findCartId(Connection conn, int userId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement("SELECT cart_id FROM cart WHERE user_id = ?")) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt(1) : null;
            }
        }
    }

    /** Total quantity across all items (stored in cart.cart_size), for the header cart badge. */
    public int countItems(int userId) throws SQLException {
        String sql = "SELECT COALESCE((SELECT cart_size FROM cart WHERE user_id = ?), 0)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** Cart contents, sorted alphabetically by product name, with the cheapest store for each product. */
    public List<CartItem> getItems(int userId) throws SQLException {
        String sql =
            "SELECT ci.cart_item_id, ci.quantity, pl.price, p.product_id, p.name, s.store_name, " +
            "       " + CATEGORY_CASE + " AS category, " +
            "       (SELECT MIN(pl2.price) FROM price_listing pl2 WHERE pl2.product_id = p.product_id) AS best_price, " +
            "       (SELECT s2.store_name FROM price_listing pl2 JOIN stores s2 ON s2.store_id = pl2.store_id " +
            "         WHERE pl2.product_id = p.product_id ORDER BY pl2.price, s2.store_name LIMIT 1) AS best_store " +
            "FROM cart c " +
            "JOIN cart_item ci ON ci.cart_id = c.cart_id " +
            "JOIN price_listing pl ON pl.listing_id = ci.listing_id " +
            "JOIN products p ON p.product_id = pl.product_id " +
            "JOIN stores s ON s.store_id = pl.store_id " +
            "WHERE c.user_id = ? " +
            "ORDER BY p.name ASC";

        List<CartItem> items = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
            PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    items.add(new CartItem(
                        rs.getInt("cart_item_id"), 
                        rs.getInt("product_id"), 
                        rs.getString("name"),
                        rs.getString("category"), 
                        rs.getString("store_name"), 
                        rs.getBigDecimal("price"),
                        rs.getInt("quantity"), 
                        rs.getBigDecimal("best_price"), 
                        rs.getString("best_store")
                    ));
                }
            }
        }
        return items;
    }

    /** Stored cart totals from the cart row (kept current by refreshCart below). */
    public static class CartTotals {
        public final int cartSize;
        public final BigDecimal totalCost;
        public CartTotals(int cartSize, BigDecimal totalCost) { this.cartSize = cartSize; this.totalCost = totalCost; }
    }

    public CartTotals getTotals(int userId) throws SQLException {
        String sql = "SELECT cart_size, total_cost FROM cart WHERE user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? new CartTotals(rs.getInt("cart_size"), rs.getBigDecimal("total_cost"))
                                 : new CartTotals(0, BigDecimal.ZERO.setScale(2));
            }
        }
    }

    // ===== Derived cart totals (cart.cart_size, cart.total_cost) =====
    // Recomputed with one plain UPDATE whenever a cart item or a listing price changes.

    private static final String REFRESH_TOTALS =
        "UPDATE cart c SET " +
        "  c.cart_size  = (SELECT COALESCE(SUM(ci.quantity), 0) FROM cart_item ci WHERE ci.cart_id = c.cart_id), " +
        "  c.total_cost = (SELECT COALESCE(SUM(ci.quantity * pl.price), 0) FROM cart_item ci " +
        "                  JOIN price_listing pl ON pl.listing_id = ci.listing_id WHERE ci.cart_id = c.cart_id)";

    /** Recompute one cart's totals. */
    static void refreshCart(Connection conn, int cartId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(REFRESH_TOTALS + " WHERE c.cart_id = ?")) {
            stmt.setInt(1, cartId);
            stmt.executeUpdate();
        }
    }

    /** Recompute every cart that holds this listing (call after its price changes). */
    public static void refreshCartsWithListing(Connection conn, int listingId) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(REFRESH_TOTALS +
                " WHERE c.cart_id IN (SELECT ci2.cart_id FROM cart_item ci2 WHERE ci2.listing_id = ?)")) {
            stmt.setInt(1, listingId);
            stmt.executeUpdate();
        }
    }

    /** Recompute all carts (call after admin deletes that remove cart items). */
    public static void refreshAllCarts(Connection conn) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(REFRESH_TOTALS)) {
            stmt.executeUpdate();
        }
    }
}
