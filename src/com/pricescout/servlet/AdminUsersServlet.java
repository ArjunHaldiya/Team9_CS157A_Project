package com.pricescout.servlet;

import java.io.IOException;
import java.sql.SQLException;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import com.pricescout.dao.AdminUserDAO;
import com.pricescout.model.User;
import com.pricescout.util.InputUtil;

@WebServlet({"/admin/users", "/admin/users/suspend", "/admin/users/restore", "/admin/users/delete"})
public class AdminUsersServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final String VIEW = "/WEB-INF/views/admin-users.jsp";
    private final AdminUserDAO dao = new AdminUserDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!requireAdmin(req, resp)) return;
        if (!"/admin/users".equals(req.getServletPath())) {
            resp.sendRedirect(req.getContextPath() + "/admin/users");
            return;
        }
        HttpSession session = req.getSession();
        req.setAttribute("flash", session.getAttribute("usersFlash"));
        req.setAttribute("flashError", session.getAttribute("usersFlashError"));
        session.removeAttribute("usersFlash");
        session.removeAttribute("usersFlashError");
        try {
            req.setAttribute("users", dao.listUsers());
        } catch (SQLException e) {
            log("Loading admin users failed", e);
            req.setAttribute("dbError", "Could not load users. Try again in a moment.");
        }
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!requireAdmin(req, resp)) return;
        Integer userId = InputUtil.parseInt(req.getParameter("userId"));
        String path = req.getServletPath();
        String message;
        boolean error = false;
        try {
            if (userId == null) {
                message = "Choose a valid user.";
                error = true;
            } else if ("/admin/users/suspend".equals(path)) {
                if (dao.setSuspended(userId, true)) message = "Account suspended.";
                else {
                    message = "That account is missing or already suspended.";
                    error = true;
                }
            } else if ("/admin/users/restore".equals(path)) {
                if (dao.setSuspended(userId, false)) message = "Account restored to CLEAN status.";
                else {
                    message = "That account is missing or is not suspended.";
                    error = true;
                }
            } else if ("/admin/users/delete".equals(path)) {
                if (dao.deleteUser(userId)) message = "Account and dependent cart and alert data deleted.";
                else {
                    message = "That account is missing or admin accounts cannot be deleted.";
                    error = true;
                }
            } else {
                message = null;
            }
        } catch (SQLException e) {
            log("Admin user change failed", e);
            message = "The account change could not be saved. Try again in a moment.";
            error = true;
        }

        HttpSession session = req.getSession();
        if (message != null) {
            session.setAttribute("usersFlash", message);
            session.setAttribute("usersFlashError", error);
        }
        resp.sendRedirect(req.getContextPath() + "/admin/users");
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
}