<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.Map, com.pricescout.model.DashboardData, com.pricescout.model.User, com.pricescout.util.HtmlUtil" %>
<%
    String ctx = request.getContextPath();
    User user = (User) session.getAttribute("user");
    DashboardData data = (DashboardData) request.getAttribute("data");
    String dbError = (String) request.getAttribute("dbError");
    long maxWins = 1;
    if (data != null) for (DashboardData.StoreRow s : data.stores) maxWins = Math.max(maxWins, s.lowestWins);
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Dashboard · PriceScout Admin</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body class="cart-page">
<header class="mini-topbar">
    <a class="mini-logo" href="<%= ctx %>/">Price<span>Scout</span> <small class="admin-tag">Admin</small></a>
    <nav>
        <a href="<%= ctx %>/admin">Dashboard</a>
        <a href="<%= ctx %>/admin/catalog">Manage catalog</a>
        <a href="<%= ctx %>/admin/prices">Manage prices</a>
        <a href="<%= ctx %>/admin/users">Manage users</a>
        <a href="<%= ctx %>/">View store</a>
        <a class="mini-user" href="<%= ctx %>/account">Hello, <%= HtmlUtil.esc(user.getName()) %></a>
        <a href="<%= ctx %>/logout">Sign out</a>
    </nav>
</header>

<main class="cart-wrap dash-wrap">
    <h1>Catalog dashboard</h1>
    <p class="dash-sub">Live summary of catalog health and customer activity.</p>
    <% if (dbError != null) { %>
    <div class="auth-error" role="alert"><%= HtmlUtil.esc(dbError) %></div>
    <% } else { %>

    <section class="dash-kpis" aria-label="Key numbers">
        <% for (Map.Entry<String, Long> k : data.kpis.entrySet()) {
               boolean warn = ("Not listed anywhere".equals(k.getKey()) || "Suspended accounts".equals(k.getKey())) && k.getValue() > 0; %>
        <div class="dash-kpi <%= warn ? "warn" : "" %>">
            <span class="dash-kpi-value"><%= String.format("%,d", k.getValue()) %></span>
            <span class="dash-kpi-label"><%= HtmlUtil.esc(k.getKey()) %></span>
        </div>
        <% } %>
    </section>

    <div class="dash-grid">
        <section class="dash-card">
            <h2>Lowest price by store</h2>
            <p class="dash-note">Out of <%= data.productsCompared %> products sold at 2 or more stores, how often each store has the lowest price. Ties count for each store.</p>
            <table class="dash-table">
                <thead><tr><th>Store</th><th>Lowest-price wins</th><th class="num">Listings</th><th class="num">Avg price</th></tr></thead>
                <tbody>
                <% for (DashboardData.StoreRow s : data.stores) { %>
                <tr>
                    <td class="dash-strong"><%= HtmlUtil.esc(s.name) %></td>
                    <td><div class="dash-bar-wrap"><span class="dash-bar" style="width:<%= Math.round(100.0 * s.lowestWins / maxWins) %>%"></span><span class="dash-bar-num"><%= s.lowestWins %></span></div></td>
                    <td class="num"><%= s.listings %></td>
                    <td class="num"><%= s.avgPrice == null ? "&ndash;" : "$" + String.format("%,.2f", s.avgPrice) %></td>
                </tr>
                <% } %>
                </tbody>
            </table>
        </section>

        <section class="dash-card">
            <h2>Catalog by category</h2>
            <p class="dash-note">Products and store listings per category, with the average listed price.</p>
            <table class="dash-table">
                <thead><tr><th>Category</th><th class="num">Products</th><th class="num">Listings</th><th class="num">Avg price</th></tr></thead>
                <tbody>
                <% for (DashboardData.CategoryRow c : data.categories) { %>
                <tr>
                    <td class="dash-strong"><%= HtmlUtil.esc(c.name) %></td>
                    <td class="num"><%= c.products %></td>
                    <td class="num"><%= c.listings %></td>
                    <td class="num"><%= c.avgPrice == null ? "&ndash;" : "$" + String.format("%,.2f", c.avgPrice) %></td>
                </tr>
                <% } %>
                </tbody>
            </table>
        </section>

        <section class="dash-card">
            <h2>Most watched products</h2>
            <p class="dash-note">Products with the most price drop alerts.</p>
            <% if (data.mostWatched.isEmpty()) { %><p class="dash-empty">No price alerts yet.</p><% } else { %>
            <table class="dash-table">
                <thead><tr><th>Product</th><th class="num">Watching</th><th class="num">Target reached</th></tr></thead>
                <tbody>
                <% for (DashboardData.ProductRow p : data.mostWatched) { %>
                <tr>
                    <td><a href="<%= ctx %>/product?id=<%= p.productId %>"><%= HtmlUtil.esc(p.name) %></a></td>
                    <td class="num"><%= p.count %></td>
                    <td class="num"><%= p.extra %></td>
                </tr>
                <% } %>
                </tbody>
            </table>
            <% } %>
        </section>

        <section class="dash-card">
            <h2>Most carted products</h2>
            <p class="dash-note">Products with the most units sitting in customers' carts.</p>
            <% if (data.mostCarted.isEmpty()) { %><p class="dash-empty">No items in carts yet.</p><% } else { %>
            <table class="dash-table">
                <thead><tr><th>Product</th><th class="num">Units</th><th class="num">Customers</th></tr></thead>
                <tbody>
                <% for (DashboardData.ProductRow p : data.mostCarted) { %>
                <tr>
                    <td><a href="<%= ctx %>/product?id=<%= p.productId %>"><%= HtmlUtil.esc(p.name) %></a></td>
                    <td class="num"><%= p.count %></td>
                    <td class="num"><%= p.extra %></td>
                </tr>
                <% } %>
                </tbody>
            </table>
            <% } %>
        </section>
    </div>
    <% } %>
</main>
</body>
</html>
