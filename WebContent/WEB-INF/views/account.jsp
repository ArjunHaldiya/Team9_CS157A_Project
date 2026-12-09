<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="com.pricescout.model.User, com.pricescout.util.HtmlUtil" %>
<%!
    /** Renders an "ok:..." / "error:..." message as a green or red banner. */
    private static String banner(Object raw) {
        if (raw == null) return "";
        String msg = raw.toString();
        boolean ok = msg.startsWith("ok:");
        String text = msg.substring(msg.indexOf(':') + 1);
        return ok ? "<div class=\"cart-flash\" role=\"status\">" + HtmlUtil.esc(text) + "</div>"
                  : "<div class=\"auth-error\" role=\"alert\">" + HtmlUtil.esc(text) + "</div>";
    }
%>
<%
    String ctx = request.getContextPath();
    User user = (User) session.getAttribute("user");
    String name = (String) request.getAttribute("name");
    String email = (String) request.getAttribute("email");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Your account · PriceScout</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body class="cart-page">
<header class="mini-topbar">
    <a class="mini-logo" href="<%= ctx %>/">Price<span>Scout</span></a>
    <nav>
        <a href="<%= ctx %>/">Continue shopping</a>
        <a href="<%= ctx %>/watchlist">Watchlist</a>
        <a href="<%= ctx %>/cart">Cart</a>
        <a href="<%= ctx %>/logout">Sign out</a>
    </nav>
</header>

<main class="cart-wrap account-wrap">
    <h1>Your account</h1>
    <p class="account-sub">Signed in as <strong><%= HtmlUtil.esc(user.getEmail()) %></strong>
        <% if (user.isAdmin()) { %> · <span class="account-role">Admin</span><% } %></p>

    <section class="account-card">
        <h2>Profile</h2>
        <%= banner(request.getAttribute("profileMsg")) %>
        <form method="post" action="<%= ctx %>/account/profile" class="account-form" novalidate>
            <label for="name">Name</label>
            <input id="name" name="name" type="text" autocomplete="name" maxlength="100" required
                   value="<%= HtmlUtil.esc(name) %>">
            <label for="email">Email</label>
            <input id="email" name="email" type="email" autocomplete="email" maxlength="150" required
                   value="<%= HtmlUtil.esc(email) %>">
            <button type="submit" class="auth-btn account-btn">Save profile</button>
        </form>
    </section>

    <section class="account-card">
        <h2>Change password</h2>
        <%= banner(request.getAttribute("passwordMsg")) %>
        <form method="post" action="<%= ctx %>/account/password" class="account-form" novalidate>
            <label for="currentPassword">Current password</label>
            <input id="currentPassword" name="currentPassword" type="password" autocomplete="current-password" required>
            <label for="newPassword">New password</label>
            <input id="newPassword" name="newPassword" type="password" autocomplete="new-password" minlength="8" required>
            <p class="auth-hint">At least 8 characters.</p>
            <label for="confirmPassword">Re-enter new password</label>
            <input id="confirmPassword" name="confirmPassword" type="password" autocomplete="new-password" required>
            <button type="submit" class="auth-btn account-btn">Change password</button>
        </form>
    </section>
</main>
</body>
</html>
