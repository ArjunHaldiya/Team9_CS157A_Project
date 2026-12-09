package com.pricescout.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import com.pricescout.model.DashboardData;

/**
 * Catalog Analytics & Reporting. Read-only: every query is a SELECT with aggregates
 * (COUNT, SUM, AVG, MIN with GROUP BY); nothing is written while building the dashboard.
 */
public class AdminDashboardDAO {

    private static final String CATEGORY_CASE =
        "CASE WHEN EXISTS (SELECT 1 FROM electronics e WHERE e.product_id = p.product_id) THEN 'Electronics' " +
        "     WHEN EXISTS (SELECT 1 FROM household h WHERE h.product_id = p.product_id) THEN 'Household' " +
        "     WHEN EXISTS (SELECT 1 FROM books b WHERE b.product_id = p.product_id) THEN 'Books' " +
        "     ELSE 'Other' END";

    public DashboardData load() throws SQLException {
        DashboardData d = new DashboardData();
        try (Connection conn = DBConnection.getConnection()) {
            loadKpis(conn, d);
            loadCategories(conn, d);
            loadStores(conn, d);
            loadMostWatched(conn, d);
            loadMostCarted(conn, d);
        }
        return d;
    }

    private void loadKpis(Connection conn, DashboardData d) throws SQLException {
        String sql =
            "SELECT " +
            " (SELECT COUNT(*) FROM products) AS products, " +
            " (SELECT COUNT(DISTINCT product_id) FROM price_listing) AS listed, " +
            " (SELECT COUNT(*) FROM price_listing) AS listings, " +
            " (SELECT COUNT(*) FROM (SELECT product_id FROM price_listing GROUP BY product_id HAVING COUNT(*) >= 2) x) AS compared, " +
            " (SELECT COUNT(*) FROM users WHERE role = 'CUSTOMER') AS customers, " +
            " (SELECT COUNT(*) FROM users WHERE account_status = 'SUSPENDED') AS suspended, " +
            " (SELECT COUNT(DISTINCT c.user_id) FROM cart c JOIN cart_item ci ON ci.cart_id = c.cart_id) AS active_carts, " +
            " (SELECT COALESCE(SUM(quantity), 0) FROM cart_item) AS cart_units, " +
            " (SELECT COUNT(*) FROM price_alert WHERE triggered = FALSE) AS alerts_watching, " +
            " (SELECT COUNT(*) FROM price_alert WHERE triggered = TRUE) AS alerts_reached, " +
            " (SELECT COUNT(*) FROM price_history WHERE recorded_at >= NOW() - INTERVAL 30 DAY) AS changes_30d";
        try (PreparedStatement stmt = conn.prepareStatement(sql); ResultSet rs = stmt.executeQuery()) {
            rs.next();
            long products = rs.getLong("products"), listed = rs.getLong("listed");
            d.kpis.put("Products", products);
            d.kpis.put("Listed in stores", listed);
            d.kpis.put("Not listed anywhere", products - listed);
            d.kpis.put("Store listings", rs.getLong("listings"));
            d.kpis.put("Customers", rs.getLong("customers"));
            d.kpis.put("Suspended accounts", rs.getLong("suspended"));
            d.kpis.put("Customers with items in cart", rs.getLong("active_carts"));
            d.kpis.put("Units in carts", rs.getLong("cart_units"));
            d.kpis.put("Price alerts watching", rs.getLong("alerts_watching"));
            d.kpis.put("Price alerts reached", rs.getLong("alerts_reached"));
            d.kpis.put("Price changes (30 days)", rs.getLong("changes_30d"));
            d.productsCompared = rs.getLong("compared");
        }
    }

    /** Products, listings and average listed price per category (category comes from the ISA subclass tables). */
    private void loadCategories(Connection conn, DashboardData d) throws SQLException {
        String sql =
            "SELECT category, COUNT(DISTINCT product_id) AS products, COUNT(listing_id) AS listings, AVG(price) AS avg_price " +
            "FROM (SELECT p.product_id, " + CATEGORY_CASE + " AS category, pl.listing_id, pl.price " +
            "      FROM products p LEFT JOIN price_listing pl ON pl.product_id = p.product_id) t " +
            "GROUP BY category ORDER BY products DESC, category";
        try (PreparedStatement stmt = conn.prepareStatement(sql); ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                d.categories.add(new DashboardData.CategoryRow(rs.getString("category"), rs.getLong("products"),
                        rs.getLong("listings"), money(rs.getBigDecimal("avg_price"))));
            }
        }
    }

    /**
     * Per store: listings, average price, and "lowest-price wins" = products (sold at 2+ stores)
     * where this store has the lowest price. Ties count for every store sharing the lowest price.
     */
    private void loadStores(Connection conn, DashboardData d) throws SQLException {
        String sql =
            "SELECT s.store_name, COUNT(pl.listing_id) AS listings, AVG(pl.price) AS avg_price, " +
            "       COALESCE(SUM(CASE WHEN pl.price = m.min_price AND m.stores >= 2 THEN 1 ELSE 0 END), 0) AS wins " +
            "FROM stores s " +
            "LEFT JOIN price_listing pl ON pl.store_id = s.store_id " +
            "LEFT JOIN (SELECT product_id, MIN(price) AS min_price, COUNT(*) AS stores " +
            "           FROM price_listing GROUP BY product_id) m ON m.product_id = pl.product_id " +
            "GROUP BY s.store_id, s.store_name " +
            "ORDER BY wins DESC, s.store_name";
        try (PreparedStatement stmt = conn.prepareStatement(sql); ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                d.stores.add(new DashboardData.StoreRow(rs.getString("store_name"), rs.getLong("listings"),
                        rs.getLong("wins"), money(rs.getBigDecimal("avg_price"))));
            }
        }
    }

    /** Customer activity: products with the most price alerts (count = watchers, extra = alerts reached). */
    private void loadMostWatched(Connection conn, DashboardData d) throws SQLException {
        String sql =
            "SELECT p.product_id, p.name, COUNT(*) AS watchers, " +
            "       SUM(CASE WHEN pa.triggered THEN 1 ELSE 0 END) AS reached " +
            "FROM price_alert pa JOIN products p ON p.product_id = pa.product_id " +
            "GROUP BY p.product_id, p.name ORDER BY watchers DESC, p.name LIMIT 5";
        try (PreparedStatement stmt = conn.prepareStatement(sql); ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                d.mostWatched.add(new DashboardData.ProductRow(rs.getInt("product_id"), rs.getString("name"),
                        rs.getLong("watchers"), rs.getLong("reached")));
            }
        }
    }

    /** Customer activity: products with the most units in carts (count = units, extra = customers). */
    private void loadMostCarted(Connection conn, DashboardData d) throws SQLException {
        String sql =
            "SELECT p.product_id, p.name, SUM(ci.quantity) AS units, COUNT(DISTINCT c.user_id) AS customers " +
            "FROM cart_item ci " +
            "JOIN cart c ON c.cart_id = ci.cart_id " +
            "JOIN price_listing pl ON pl.listing_id = ci.listing_id " +
            "JOIN products p ON p.product_id = pl.product_id " +
            "GROUP BY p.product_id, p.name ORDER BY units DESC, p.name LIMIT 5";
        try (PreparedStatement stmt = conn.prepareStatement(sql); ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                d.mostCarted.add(new DashboardData.ProductRow(rs.getInt("product_id"), rs.getString("name"),
                        rs.getLong("units"), rs.getLong("customers")));
            }
        }
    }

    private static java.math.BigDecimal money(java.math.BigDecimal v) {
        return v == null ? null : v.setScale(2, java.math.RoundingMode.HALF_UP);
    }
}
