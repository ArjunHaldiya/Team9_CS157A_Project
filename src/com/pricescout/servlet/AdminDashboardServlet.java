package com.pricescout.servlet;

import java.io.IOException;
import java.sql.SQLException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.pricescout.dao.AdminDashboardDAO;

/** Admin analytics dashboard (read-only). AuthFilter only lets ADMIN users reach /admin URLs. */
@WebServlet({"/admin", "/admin/dashboard"})
public class AdminDashboardServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private final AdminDashboardDAO dao = new AdminDashboardDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        try {
            req.setAttribute("data", dao.load());
        } catch (SQLException e) {
            log("Loading dashboard failed", e);
            req.setAttribute("dbError", "Could not load the dashboard. Try again in a moment.");
        }
        req.getRequestDispatcher("/WEB-INF/views/admin-dashboard.jsp").forward(req, resp);
    }
}
