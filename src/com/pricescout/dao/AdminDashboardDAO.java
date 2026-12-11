package com.pricescout.dao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

import com.pricescout.model.DashboardData;

/**
 * Catalog Analytics & Reporting. Read-only: every query is a SELECT with aggregates
 * (COUNT, SUM, AVG, MIN with GROUP BY); nothing is written while building the dashboard.
 */
public class AdminDashboardDAO {

    private static final int TOP_N = 5;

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
            " (SELECT SUM(quantity) FROM cart_item) AS cart_units, " +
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
            d.kpis.put("Units in carts", rs.getLong("cart_units"));   // SUM is NULL with no items; getLong gives 0
            d.kpis.put("Price alerts watching", rs.getLong("alerts_watching"));
            d.kpis.put("Price alerts reached", rs.getLong("alerts_reached"));
            d.kpis.put("Price changes (30 days)", rs.getLong("changes_30d"));
            d.productsCompared = rs.getLong("compared");
        }
    }

    /** Products, listings and average listed price per category. */
    private void loadCategories(Connection conn, DashboardData d) throws SQLException {
        String sql =
            "SELECT cat.category, COUNT(DISTINCT p.product_id) AS products, COUNT(pl.listing_id) AS listings, " +
            "       AVG(pl.price) AS avg_price " +
            "FROM products p" + Categories.JOIN +
            "LEFT JOIN price_listing pl ON pl.product_id = p.product_id " +
            "GROUP BY cat.category ORDER BY products DESC, cat.category";
        try (PreparedStatement stmt = conn.prepareStatement(sql); ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                d.categories.add(new DashboardData.CategoryRow(Categories.label(rs.getString("category")),
                        rs.getLong("products"), rs.getLong("listings"), money(rs.getBigDecimal("avg_price"))));
            }
        }
    }

    /**
     * Per store: listings, average price, and "lowest-price wins" = products (sold at 2+ stores)
     * where this store has the lowest price. Ties count for every store sharing the lowest price.
     */
    private void loadStores(Connection conn, DashboardData d) throws SQLException {
        String winsSql =
            "SELECT pl.store_id, COUNT(*) AS wins " +
            "FROM price_listing pl " +
            "JOIN (SELECT product_id, MIN(price) AS min_price FROM price_listing " +
            "      GROUP BY product_id HAVING COUNT(*) >= 2) m " +
            "  ON m.product_id = pl.product_id AND pl.price = m.min_price " +
            "GROUP BY pl.store_id";
        Map<Integer, Long> wins = new HashMap<>();
        try (PreparedStatement stmt = conn.prepareStatement(winsSql); ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) wins.put(rs.getInt("store_id"), rs.getLong("wins"));
        }
        String storesSql =
            "SELECT s.store_id, s.store_name, COUNT(pl.listing_id) AS listings, AVG(pl.price) AS avg_price " +
            "FROM stores s LEFT JOIN price_listing pl ON pl.store_id = s.store_id " +
            "GROUP BY s.store_id, s.store_name ORDER BY s.store_name";
        try (PreparedStatement stmt = conn.prepareStatement(storesSql); ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                long w = wins.containsKey(rs.getInt("store_id")) ? wins.get(rs.getInt("store_id")) : 0;
                d.stores.add(new DashboardData.StoreRow(rs.getString("store_name"), rs.getLong("listings"),
                        w, money(rs.getBigDecimal("avg_price"))));
            }
        }
        d.stores.sort((a, b) -> Long.compare(b.lowestWins, a.lowestWins));   // most wins first
    }

    /** Customer activity: products with the most price alerts (count = watchers, extra = alerts reached). */
    private void loadMostWatched(Connection conn, DashboardData d) throws SQLException {
        String sql =
            "SELECT p.product_id, p.name, COUNT(*) AS watchers, SUM(pa.triggered) AS reached " +
            "FROM price_alert pa JOIN products p ON p.product_id = pa.product_id " +
            "GROUP BY p.product_id, p.name ORDER BY watchers DESC, p.name";
        try (PreparedStatement stmt = conn.prepareStatement(sql); ResultSet rs = stmt.executeQuery()) {
            while (rs.next() && d.mostWatched.size() < TOP_N) {   // keep only the top 5 rows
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
            "GROUP BY p.product_id, p.name ORDER BY units DESC, p.name";
        try (PreparedStatement stmt = conn.prepareStatement(sql); ResultSet rs = stmt.executeQuery()) {
            while (rs.next() && d.mostCarted.size() < TOP_N) {    // keep only the top 5 rows
                d.mostCarted.add(new DashboardData.ProductRow(rs.getInt("product_id"), rs.getString("name"),
                        rs.getLong("units"), rs.getLong("customers")));
            }
        }
    }

    private static BigDecimal money(BigDecimal v) {
        return v == null ? null : v.setScale(2, RoundingMode.HALF_UP);
    }
}
