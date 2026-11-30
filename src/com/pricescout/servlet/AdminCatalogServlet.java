package com.pricescout.servlet;

import java.io.IOException;
import java.sql.SQLException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import com.pricescout.dao.AdminCatalogDAO;
import com.pricescout.model.User;
import com.pricescout.util.InputUtil;

@WebServlet({"/admin/catalog", "/admin/catalog/product/save", "/admin/catalog/product/delete"})
public class AdminCatalogServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final String VIEW = "/WEB-INF/views/admin-catalog.jsp";
    private static final int MYSQL_FOREIGN_KEY_FAIL = 1452;
    private final AdminCatalogDAO dao = new AdminCatalogDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!requireAdmin(req, resp)) return;
        if (!"/admin/catalog".equals(req.getServletPath())) {
            resp.sendRedirect(req.getContextPath() + "/admin/catalog");
            return;
        }
        HttpSession session = req.getSession();
        req.setAttribute("flash", session.getAttribute("catalogFlash"));
        req.setAttribute("flashError", session.getAttribute("catalogFlashError"));
        session.removeAttribute("catalogFlash");
        session.removeAttribute("catalogFlashError");
        try {
            req.setAttribute("categories", dao.listCategories());
            req.setAttribute("products", dao.listProducts());
        } catch (SQLException e) {
            log("Loading admin catalog failed", e);
            req.setAttribute("dbError", "Could not load the catalog. Try again in a moment.");
        }
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!requireAdmin(req, resp)) return;
        req.setCharacterEncoding("UTF-8");
        String message;
        boolean error = false;
        try {
            switch (req.getServletPath()) {
                case "/admin/catalog/product/save": {
                    Integer productId = optionalId(req.getParameter("productId"));
                    Integer categoryId = InputUtil.parseInt(req.getParameter("categoryId"));
                    String name = clean(req.getParameter("name"));
                    String description = clean(req.getParameter("description"));
                    String rawImage = clean(req.getParameter("imageUrl"));
                    String imageUrl = rawImage.isEmpty() ? null : InputUtil.webUrlOrNull(rawImage);
                    Integer warrantyMonths = optionalNonNegativeInt(req.getParameter("warrantyMonths"));
                    if (req.getParameter("productId") != null && productId == null) {
                        message = "Choose a valid product.";
                        error = true;
                    } else if (categoryId == null || !validName(name, 200) || description.length() > 2000) {
                        message = "Enter a product name (1 to 200 characters), description (up to 2,000 characters), and category.";
                        error = true;
                    } else if (!rawImage.isEmpty() && (imageUrl == null || imageUrl.length() > 500)) {
                        message = "The image link must start with http:// or https:// (500 characters max).";
                        error = true;
                    } else if (Integer.valueOf(1).equals(categoryId) && req.getParameter("warrantyMonths") != null
                               && !req.getParameter("warrantyMonths").trim().isEmpty() && warrantyMonths == null) {
                        message = "Warranty months must be a non-negative whole number.";
                        error = true;
                    } else {
                        Integer savedId = dao.saveProduct(productId, categoryId, name,
                            nullable(description), imageUrl, clean(req.getParameter("brand")),
                            clean(req.getParameter("modelNumber")), warrantyMonths,
                            clean(req.getParameter("material")), clean(req.getParameter("dimensions")),
                            clean(req.getParameter("author")), clean(req.getParameter("isbn")),
                            clean(req.getParameter("publisher")));
                        if (savedId == null) {
                            message = "The product or category no longer exists.";
                            error = true;
                        } else {
                            message = productId == null ? "Product added." : "Product updated.";
                        }
                    }
                    break;
                }
                case "/admin/catalog/product/delete": {
                    Integer productId = InputUtil.parseInt(req.getParameter("productId"));
                    if (productId == null || !dao.deleteProduct(productId)) {
                        message = "That product no longer exists.";
                        error = true;
                    } else {
                        message = "Product and its listings, history, cart entries, and alerts deleted.";
                    }
                    break;
                }
                default:
                    message = null;
            }
        } catch (SQLException e) {
            error = true;
            if (e.getErrorCode() == MYSQL_FOREIGN_KEY_FAIL) {
                message = "The product is still referenced by another record.";
            } else {
                log("Admin catalog change failed", e);
                message = "The change could not be saved, and nothing was changed. Try again in a moment.";
            }
        }
        HttpSession session = req.getSession();
        if (message != null) {
            session.setAttribute("catalogFlash", message);
            session.setAttribute("catalogFlashError", error);
        }
        resp.sendRedirect(req.getContextPath() + "/admin/catalog");
    }

    private static boolean requireAdmin(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        User user = session == null ? null : (User) session.getAttribute("user");
        if (user == null || !user.isAdmin()) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN, "Admins only");
            return false;
        }
        return true;
    }

    private static boolean validName(String name, int maxLength) {
        return name != null && !name.isEmpty() && name.length() <= maxLength;
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private static String nullable(String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    private static Integer optionalId(String value) {
        return value == null || value.trim().isEmpty() ? null : InputUtil.parseInt(value);
    }

    private static Integer optionalNonNegativeInt(String value) {
        if (value == null || value.trim().isEmpty()) return null;
        Integer parsed = InputUtil.parseInt(value);
        return parsed != null && parsed >= 0 ? parsed : null;
    }
}