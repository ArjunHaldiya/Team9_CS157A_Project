<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.List, java.text.SimpleDateFormat" %>
<%@ page import="com.pricescout.model.AdminUser, com.pricescout.model.User, com.pricescout.util.HtmlUtil" %>
<%
    String ctx = request.getContextPath();
    User user = (User) session.getAttribute("user");
    @SuppressWarnings("unchecked")
    List<AdminUser> users = (List<AdminUser>) request.getAttribute("users");
    String flash = (String) request.getAttribute("flash");
    boolean flashError = Boolean.TRUE.equals(request.getAttribute("flashError"));
    String dbError = (String) request.getAttribute("dbError");
    SimpleDateFormat dateFmt = new SimpleDateFormat("MMM d, yyyy h:mm a");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Manage users · PriceScout Admin</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body class="cart-page">
<header class="mini-topbar">
    <a class="mini-logo" href="<%= ctx %>/">Price<span>Scout</span> <small class="admin-tag">Admin</small></a>
    <nav>
        <a href="<%= ctx %>/admin">Dashboard</a>
        <a href="<%= ctx %>/admin/catalog">Manage catalog</a>
        <a href="<%= ctx %>/admin/prices">Manage prices</a>
        <a href="<%= ctx %>/">View store</a>
        <a class="mini-user" href="<%= ctx %>/account">Hello, <%= HtmlUtil.esc(user.getName()) %></a>
        <a href="<%= ctx %>/logout">Sign out</a>
    </nav>
</header>

<main class="cart-wrap">
    <h1>Manage users</h1>
    <% if (flash != null) { %>
    <div class="<%= flashError ? "auth-error" : "cart-flash" %>" role="<%= flashError ? "alert" : "status" %>"><%= HtmlUtil.esc(flash) %></div>
    <% } %>
    <% if (dbError != null) { %><div class="auth-error" role="alert"><%= HtmlUtil.esc(dbError) %></div><% } %>

    <section class="pd-card">
        <h2>Accounts</h2>
        <% if (users != null && users.isEmpty()) { %><p class="hist-empty">No user accounts found.</p><% } %>
        <% if (users != null && !users.isEmpty()) { %>
        <table class="pd-table adm-table">
            <thead><tr><th>Name</th><th>Email</th><th>Role</th><th>Created</th><th>Status</th><th>Actions</th></tr></thead>
            <tbody>
            <% for (AdminUser account : users) { %>
                <tr>
                    <td><%= HtmlUtil.esc(account.getName()) %></td>
                    <td><%= HtmlUtil.esc(account.getEmail()) %></td>
                    <td><%= HtmlUtil.esc(account.getRole()) %></td>
                    <td><%= account.getCreatedAt() == null ? "&mdash;" : dateFmt.format(account.getCreatedAt()) %></td>
                    <td><%= HtmlUtil.esc(account.getAccountStatus()) %></td>
                    <td>
                        <% if (account.isSuspended()) { %>
                        <form method="post" action="<%= ctx %>/admin/users/restore" class="user-action-form">
                            <input type="hidden" name="userId" value="<%= account.getUserId() %>">
                            <button type="submit" class="cart-btn">Restore</button>
                        </form>
                        <% } else if ("ADMIN".equals(account.getRole())) { %>
                        <span>Admin accounts cannot be suspended </span>
                        <% } else { %>
                        <form method="post" action="<%= ctx %>/admin/users/suspend" class="user-action-form" onsubmit="return confirm('Suspend this account? It will be blocked on its next request.');">
                            <input type="hidden" name="userId" value="<%= account.getUserId() %>">
                            <button type="submit" class="cart-btn">Suspend</button>
                        </form>
                        <% } %>
                        <% if (!"ADMIN".equals(account.getRole())) { %>
                        <form method="post" action="<%= ctx %>/admin/users/delete" class="user-action-form" onsubmit="return confirm('Permanently delete this account? Its cart and price alerts will also be deleted.');">
                            <input type="hidden" name="userId" value="<%= account.getUserId() %>">
                            <button type="submit" class="cart-link-btn">Delete</button>
                        </form>
                        <% } else { %>
                        <span>or deleted.</span>
                        <% } %>
                    </td>
                </tr>
            <% } %>
            </tbody>
        </table>
        <% } %>
    </section>
</main>
</body>
</html>