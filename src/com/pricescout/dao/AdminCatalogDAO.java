package com.pricescout.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import com.pricescout.model.AdminCategory;
import com.pricescout.model.AdminProduct;

public class AdminCatalogDAO {

    private static final String CATEGORY_LABEL =
        "CASE WHEN e.product_id IS NOT NULL THEN 'Electronics' " +
        "     WHEN h.product_id IS NOT NULL THEN 'Household' " +
        "     WHEN b.product_id IS NOT NULL THEN 'Books' ELSE 'Other' END";
    private static final String CATEGORY_TYPE =
        "CASE WHEN e.product_id IS NOT NULL THEN 'ELECTRONICS' " +
        "     WHEN h.product_id IS NOT NULL THEN 'HOUSEHOLD' " +
        "     WHEN b.product_id IS NOT NULL THEN 'BOOKS' ELSE 'OTHER' END";
    private static final String CATEGORY_ID =
        "CASE WHEN e.product_id IS NOT NULL THEN 1 " +
        "     WHEN h.product_id IS NOT NULL THEN 2 " +
        "     WHEN b.product_id IS NOT NULL THEN 3 ELSE 4 END";

    public List<AdminCategory> listCategories() {
        List<AdminCategory> categories = new ArrayList<>();
        categories.add(new AdminCategory(1, "Electronics", "ELECTRONICS"));
        categories.add(new AdminCategory(2, "Household", "HOUSEHOLD"));
        categories.add(new AdminCategory(3, "Books", "BOOKS"));
        categories.add(new AdminCategory(4, "Other", "OTHER"));
        return categories;
    }

    public List<AdminProduct> listProducts() throws SQLException {
        List<AdminProduct> products = new ArrayList<>();
        String sql =
            "SELECT p.product_id, p.name, p.description, p.image_url, " + CATEGORY_ID + " AS category_id, " +
            CATEGORY_LABEL + " AS category_name, " + CATEGORY_TYPE + " AS category_type, " +
            "e.brand AS e_brand, e.model_number, e.warranty_months, " +
            "h.brand AS h_brand, h.material, h.dimensions, b.author, b.isbn, b.publisher " +
            "FROM products p " +
            "LEFT JOIN electronics e ON e.product_id = p.product_id " +
            "LEFT JOIN household h ON h.product_id = p.product_id " +
            "LEFT JOIN books b ON b.product_id = p.product_id ORDER BY p.name";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                int warranty = rs.getInt("warranty_months");
                Integer warrantyMonths = rs.wasNull() ? null : warranty;
                products.add(new AdminProduct(
                    rs.getInt("product_id"), rs.getString("name"), rs.getString("description"),
                    rs.getString("image_url"), rs.getInt("category_id"), rs.getString("category_name"),
                    rs.getString("category_type"), rs.getString("e_brand"), rs.getString("model_number"),
                    warrantyMonths, rs.getString("material"), rs.getString("dimensions"),
                    rs.getString("author"), rs.getString("isbn"), rs.getString("publisher")));
            }
        }
        return products;
    }

    /** Inserts or updates a product and synchronizes its matching ISA subtype in one transaction. */
    public Integer saveProduct(Integer productId, int categoryId, String name, String description, String imageUrl,
                               String brand, String modelNumber, Integer warrantyMonths, String material,
                               String dimensions, String author, String isbn, String publisher) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String categoryType = categoryTypeForId(categoryId);
                if (categoryType == null) {
                    conn.rollback();
                    return null;
                }

                int savedId;
                if (productId == null) {
                    String insert = "INSERT INTO products (name, description, image_url) VALUES (?, ?, ?)";
                    try (PreparedStatement stmt = conn.prepareStatement(insert, Statement.RETURN_GENERATED_KEYS)) {
                        bindProduct(stmt, name, description, imageUrl);
                        stmt.executeUpdate();
                        try (ResultSet keys = stmt.getGeneratedKeys()) {
                            if (!keys.next()) throw new SQLException("Product ID was not generated");
                            savedId = keys.getInt(1);
                        }
                    }
                } else {
                    try (PreparedStatement lock = conn.prepareStatement(
                            "SELECT product_id FROM products WHERE product_id = ? FOR UPDATE")) {
                        lock.setInt(1, productId);
                        try (ResultSet rs = lock.executeQuery()) {
                            if (!rs.next()) {
                                conn.rollback();
                                return null;
                            }
                        }
                    }
                    String update = "UPDATE products SET name = ?, description = ?, image_url = ? WHERE product_id = ?";
                    try (PreparedStatement stmt = conn.prepareStatement(update)) {
                        bindProduct(stmt, name, description, imageUrl);
                        stmt.setInt(4, productId);
                        stmt.executeUpdate();
                    }
                    savedId = productId;
                    deleteSubtypeRows(conn, savedId);
                }

                insertSubtype(conn, savedId, categoryType, brand, modelNumber, warrantyMonths,
                              material, dimensions, author, isbn, publisher);
                conn.commit();
                return savedId;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    /** Deletes the product and every row that references its store listings in one transaction. */
    public boolean deleteProduct(int productId) throws SQLException {
        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement lock = conn.prepareStatement(
                        "SELECT product_id FROM products WHERE product_id = ? FOR UPDATE")) {
                    lock.setInt(1, productId);
                    try (ResultSet rs = lock.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                    }
                }
                deleteWhere(conn, "DELETE FROM cart_item WHERE listing_id IN (SELECT listing_id FROM price_listing WHERE product_id = ?)", productId);
                deleteWhere(conn, "DELETE FROM price_history WHERE listing_id IN (SELECT listing_id FROM price_listing WHERE product_id = ?)", productId);
                deleteWhere(conn, "DELETE FROM price_listing WHERE product_id = ?", productId);
                deleteWhere(conn, "DELETE FROM price_alert WHERE product_id = ?", productId);
                deleteSubtypeRows(conn, productId);
                deleteWhere(conn, "DELETE FROM products WHERE product_id = ?", productId);
                CartDAO.refreshAllCarts(conn); // its cart items were removed
            conn.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    private static void bindProduct(PreparedStatement stmt, String name, String description,
                                    String imageUrl) throws SQLException {
        stmt.setString(1, name);
        stmt.setString(2, description);
        stmt.setString(3, imageUrl);
    }

    private static String categoryTypeForId(int categoryId) {
        switch (categoryId) {
            case 1: return "ELECTRONICS";
            case 2: return "HOUSEHOLD";
            case 3: return "BOOKS";
            case 4: return "OTHER";
            default: return null;
        }
    }

    private static void insertSubtype(Connection conn, int productId, String categoryType, String brand,
                                      String modelNumber, Integer warrantyMonths, String material,
                                      String dimensions, String author, String isbn, String publisher) throws SQLException {
        String sql;
        switch (categoryType) {
            case "ELECTRONICS":
                sql = "INSERT INTO electronics (product_id, brand, model_number, warranty_months) VALUES (?, ?, ?, ?)";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, productId);
                    stmt.setString(2, brand);
                    stmt.setString(3, modelNumber);
                    if (warrantyMonths == null) stmt.setNull(4, java.sql.Types.INTEGER);
                    else stmt.setInt(4, warrantyMonths);
                    stmt.executeUpdate();
                }
                break;
            case "HOUSEHOLD":
                sql = "INSERT INTO household (product_id, brand, material, dimensions) VALUES (?, ?, ?, ?)";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, productId);
                    stmt.setString(2, brand);
                    stmt.setString(3, material);
                    stmt.setString(4, dimensions);
                    stmt.executeUpdate();
                }
                break;
            case "BOOKS":
                sql = "INSERT INTO books (product_id, author, isbn, publisher) VALUES (?, ?, ?, ?)";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setInt(1, productId);
                    stmt.setString(2, author);
                    stmt.setString(3, isbn);
                    stmt.setString(4, publisher);
                    stmt.executeUpdate();
                }
                break;
            default:
                break;
        }
    }

    private static void deleteSubtypeRows(Connection conn, int productId) throws SQLException {
        deleteWhere(conn, "DELETE FROM electronics WHERE product_id = ?", productId);
        deleteWhere(conn, "DELETE FROM household WHERE product_id = ?", productId);
        deleteWhere(conn, "DELETE FROM books WHERE product_id = ?", productId);
    }

    private static void deleteWhere(Connection conn, String sql, int id) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            stmt.executeUpdate();
        }
    }
}