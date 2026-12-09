package com.pricescout.servlet;

import java.io.IOException;
import java.sql.SQLException;
import java.util.regex.Pattern;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import com.pricescout.dao.UserDAO;
import com.pricescout.model.User;
import com.pricescout.util.PasswordUtil;

/**
 * Account Management: a signed-in user views and edits their own profile and changes their password.
 * Every change is an UPDATE to that user's own row in users (the id always comes from the session,
 * never from the form). AuthFilter sends guests to the login page.
 */
@WebServlet({"/account", "/account/profile", "/account/password"})
public class AccountServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private static final String VIEW = "/WEB-INF/views/account.jsp";
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MIN_PASSWORD = 8;
    private static final int MAX_PASSWORD = 128;

    private final UserDAO userDAO = new UserDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if (!"/account".equals(req.getServletPath())) {
            resp.sendRedirect(req.getContextPath() + "/account");
            return;
        }
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("user");
        moveFlash(session, req, "profileMsg");
        moveFlash(session, req, "passwordMsg");
        if (req.getAttribute("name") == null) req.setAttribute("name", user.getName());
        if (req.getAttribute("email") == null) req.setAttribute("email", user.getEmail());
        req.getRequestDispatcher(VIEW).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        HttpSession session = req.getSession();
        User user = (User) session.getAttribute("user");
        try {
            if ("/account/profile".equals(req.getServletPath())) {
                updateProfile(req, resp, session, user);
            } else if ("/account/password".equals(req.getServletPath())) {
                changePassword(req, resp, session, user);
            } else {
                resp.sendRedirect(req.getContextPath() + "/account");
            }
        } catch (SQLException e) {
            log("Account update failed", e);
            session.setAttribute("profileMsg", "error:Could not reach the database. Try again in a moment.");
            resp.sendRedirect(req.getContextPath() + "/account");
        }
    }

    private void updateProfile(HttpServletRequest req, HttpServletResponse resp, HttpSession session, User user)
            throws SQLException, ServletException, IOException {
        String name = LoginServlet.trim(req.getParameter("name"));
        String email = LoginServlet.trim(req.getParameter("email")).toLowerCase();

        String error = null;
        if (name.isEmpty()) error = "Name is required.";
        else if (name.length() > 100) error = "Name must be 100 characters or fewer.";
        else if (email.length() > 150 || !EMAIL.matcher(email).matches()) error = "Enter a valid email address.";
        else if (userDAO.emailTakenByOther(email, user.getId())) error = "Another account already uses that email.";

        if (error != null) {
            req.setAttribute("profileMsg", "error:" + error);
            req.setAttribute("name", name);
            req.setAttribute("email", email);
            req.getRequestDispatcher(VIEW).forward(req, resp);
            return;
        }
        if (name.equals(user.getName()) && email.equals(user.getEmail())) {
            session.setAttribute("profileMsg", "ok:No changes to save.");
        } else {
            userDAO.updateProfile(user.getId(), name, email);
            session.setAttribute("user", new User(user.getId(), name, email, user.getRole()));
            session.setAttribute("profileMsg", "ok:Profile updated.");
        }
        resp.sendRedirect(req.getContextPath() + "/account");
    }

    private void changePassword(HttpServletRequest req, HttpServletResponse resp, HttpSession session, User user)
            throws SQLException, IOException {
        String current = req.getParameter("currentPassword") == null ? "" : req.getParameter("currentPassword");
        String next = req.getParameter("newPassword") == null ? "" : req.getParameter("newPassword");
        String confirm = req.getParameter("confirmPassword") == null ? "" : req.getParameter("confirmPassword");

        String error = null;
        if (current.isEmpty() || next.isEmpty() || confirm.isEmpty()) error = "Fill in all three password fields.";
        else if (!PasswordUtil.verify(current, userDAO.getPasswordHash(user.getId()))) error = "Your current password is incorrect.";
        else if (next.length() < MIN_PASSWORD) error = "New password must be at least " + MIN_PASSWORD + " characters.";
        else if (next.length() > MAX_PASSWORD) error = "New password must be " + MAX_PASSWORD + " characters or fewer.";
        else if (!next.equals(confirm)) error = "New passwords don't match.";
        else if (next.equals(current)) error = "New password must be different from your current one.";

        if (error != null) {
            session.setAttribute("passwordMsg", "error:" + error);
        } else {
            userDAO.updatePassword(user.getId(), next);
            req.changeSessionId(); // fresh session id after a credential change
            session = req.getSession();
            session.setAttribute("passwordMsg", "ok:Password changed.");
        }
        resp.sendRedirect(req.getContextPath() + "/account");
    }

    /** Messages are stored as "ok:..." or "error:..." and shown once. */
    private static void moveFlash(HttpSession session, HttpServletRequest req, String key) {
        Object msg = session.getAttribute(key);
        if (msg != null) {
            req.setAttribute(key, msg);
            session.removeAttribute(key);
        }
    }
}
