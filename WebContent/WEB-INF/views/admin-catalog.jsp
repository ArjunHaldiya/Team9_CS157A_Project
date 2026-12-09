<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ page import="java.util.List" %>
<%@ page import="com.pricescout.model.AdminCategory, com.pricescout.model.AdminProduct, com.pricescout.model.User, com.pricescout.util.HtmlUtil" %>
<%
    String ctx = request.getContextPath();
    User user = (User) session.getAttribute("user");
    @SuppressWarnings("unchecked")
    List<AdminCategory> categories = (List<AdminCategory>) request.getAttribute("categories");
    @SuppressWarnings("unchecked")
    List<AdminProduct> products = (List<AdminProduct>) request.getAttribute("products");
    String flash = (String) request.getAttribute("flash");
    boolean flashError = Boolean.TRUE.equals(request.getAttribute("flashError"));
    String dbError = (String) request.getAttribute("dbError");
%>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Manage catalog · PriceScout Admin</title>
    <link rel="stylesheet" href="<%= ctx %>/css/style.css">
</head>
<body class="cart-page">
<header class="mini-topbar">
    <a class="mini-logo" href="<%= ctx %>/">Price<span>Scout</span> <small class="admin-tag">Admin</small></a>
    <nav>
        <a href="<%= ctx %>/admin">Dashboard</a>
        <a href="<%= ctx %>/admin/users">Manage users</a>
        <a href="<%= ctx %>/admin/prices">Manage prices</a>
        <a href="<%= ctx %>/">View store</a>
        <a class="mini-user" href="<%= ctx %>/account">Hello, <%= HtmlUtil.esc(user.getName()) %></a>
        <a href="<%= ctx %>/logout">Sign out</a>
    </nav>
</header>

<main class="cart-wrap">
    <h1>Manage catalog</h1>
    <% if (flash != null) { %>
    <div class="<%= flashError ? "auth-error" : "cart-flash" %>" role="<%= flashError ? "alert" : "status" %>"><%= HtmlUtil.esc(flash) %></div>
    <% } %>
    <% if (dbError != null) { %><div class="auth-error" role="alert"><%= HtmlUtil.esc(dbError) %></div><% } %>

    <% if (categories != null) { %>
    <section class="pd-card">
        <h2>Product categories</h2>
        <table class="pd-table adm-table">
            <thead><tr><th>Category</th><th>Category-specific attributes</th></tr></thead>
            <tbody>
            <% for (AdminCategory category : categories) { %>
                <tr>
                    <td><%= HtmlUtil.esc(category.getName()) %></td>
                    <td>
                        <% if ("ELECTRONICS".equals(category.getCategoryType())) { %>Brand, Model Number, Warranty Months
                        <% } else if ("HOUSEHOLD".equals(category.getCategoryType())) { %>Brand, Material, Dimensions
                        <% } else if ("BOOKS".equals(category.getCategoryType())) { %>Author, ISBN, Publisher
                        <% } else { %>Products with only Shared Attributes<% } %>
                    </td>
                </tr>
            <% } %>
            </tbody>
        </table>
    </section>

    <section class="pd-card" data-product-editor>
        <h2>Add a product</h2>
        <form method="post" action="<%= ctx %>/admin/catalog/product/save" class="adm-add">
            <label>Name<input type="text" name="name" maxlength="200" required></label>
            <label>Category
                <select name="categoryId" data-category-select required>
                    <% for (AdminCategory category : categories) { %>
                    <option value="<%= category.getCategoryId() %>" data-category-type="<%= category.getCategoryType() %>"><%= HtmlUtil.esc(category.getName()) %></option>
                    <% } %>
                </select>
            </label>
            <input type="hidden" name="categoryType" data-category-type-input>
            <label>Description<textarea name="description" maxlength="2000" rows="3"></textarea></label>
            <label>Image URL<input type="url" name="imageUrl" maxlength="500"></label>
            <div class="category-fields" data-fields="ELECTRONICS">
                <label>Brand<input name="brand" maxlength="100"></label>
                <label>Model number<input name="modelNumber" maxlength="100"></label>
                <label>Warranty months<input type="number" name="warrantyMonths" min="0" step="1"></label>
            </div>
            <div class="category-fields" data-fields="HOUSEHOLD" hidden>
                <label>Brand<input name="brand" maxlength="100"></label>
                <label>Material<input name="material" maxlength="100"></label>
                <label>Dimensions<input name="dimensions" maxlength="100"></label>
            </div>
            <div class="category-fields" data-fields="BOOKS" hidden>
                <label>Author<input name="author" maxlength="150"></label>
                <label>ISBN<input name="isbn" maxlength="20"></label>
                <label>Publisher<input name="publisher" maxlength="150"></label>
            </div>
            <button type="submit" class="btn btn-primary">Add product</button>
        </form>
    </section>

    <section>
        <h2>Products</h2>
        <% if (products == null || products.isEmpty()) { %><p class="hist-empty">No products found.</p><% } %>
        <% if (products != null) for (AdminProduct product : products) { %>
        <details class="pd-card" data-product-editor>
            <summary><strong><%= HtmlUtil.esc(product.getName()) %></strong> <span class="category-tag"><%= HtmlUtil.esc(product.getCategoryName()) %></span></summary>
            <form method="post" action="<%= ctx %>/admin/catalog/product/save" class="adm-add">
                <input type="hidden" name="productId" value="<%= product.getProductId() %>">
                <label>Name<input type="text" name="name" maxlength="200" required value="<%= HtmlUtil.esc(product.getName()) %>"></label>
                <label>Category
                    <select name="categoryId" data-category-select required>
                        <% for (AdminCategory category : categories) { %>
                        <option value="<%= category.getCategoryId() %>" data-category-type="<%= category.getCategoryType() %>" <%= category.getCategoryId() == product.getCategoryId() ? "selected" : "" %>><%= HtmlUtil.esc(category.getName()) %></option>
                        <% } %>
                    </select>
                </label>
                <input type="hidden" name="categoryType" data-category-type-input>
                <label>Description<textarea name="description" maxlength="2000" rows="3"><%= HtmlUtil.esc(product.getDescription()) %></textarea></label>
                <label>Image URL<input type="url" name="imageUrl" maxlength="500" value="<%= HtmlUtil.esc(product.getImageUrl()) %>"></label>
                <div class="category-fields" data-fields="ELECTRONICS" <%= "ELECTRONICS".equals(product.getCategoryType()) ? "" : "hidden" %>>
                    <label>Brand<input name="brand" maxlength="100" value="<%= HtmlUtil.esc(product.getBrand()) %>"></label>
                    <label>Model number<input name="modelNumber" maxlength="100" value="<%= HtmlUtil.esc(product.getModelNumber()) %>"></label>
                    <label>Warranty months<input type="number" name="warrantyMonths" min="0" step="1" value="<%= product.getWarrantyMonths() == null ? "" : product.getWarrantyMonths() %>"></label>
                </div>
                <div class="category-fields" data-fields="HOUSEHOLD" <%= "HOUSEHOLD".equals(product.getCategoryType()) ? "" : "hidden" %>>
                    <label>Brand<input name="brand" maxlength="100" value="<%= HtmlUtil.esc(product.getBrand()) %>"></label>
                    <label>Material<input name="material" maxlength="100" value="<%= HtmlUtil.esc(product.getMaterial()) %>"></label>
                    <label>Dimensions<input name="dimensions" maxlength="100" value="<%= HtmlUtil.esc(product.getDimensions()) %>"></label>
                </div>
                <div class="category-fields" data-fields="BOOKS" <%= "BOOKS".equals(product.getCategoryType()) ? "" : "hidden" %>>
                    <label>Author<input name="author" maxlength="150" value="<%= HtmlUtil.esc(product.getAuthor()) %>"></label>
                    <label>ISBN<input name="isbn" maxlength="20" value="<%= HtmlUtil.esc(product.getIsbn()) %>"></label>
                    <label>Publisher<input name="publisher" maxlength="150" value="<%= HtmlUtil.esc(product.getPublisher()) %>"></label>
                </div>
                <button type="submit" class="cart-btn">Save product</button>
            </form>
            <form method="post" action="<%= ctx %>/admin/catalog/product/delete" onsubmit="return confirm('Delete this product and its listings, price history, carts, and alerts?');">
                <input type="hidden" name="productId" value="<%= product.getProductId() %>">
                <button type="submit" class="cart-link-btn">Delete product</button>
            </form>
        </details>
        <% } %>
    </section>
    <% } %>
</main>
<script>
document.querySelectorAll('[data-product-editor]').forEach(function (editor) {
    var select = editor.querySelector('[data-category-select]');
    var typeInput = editor.querySelector('[data-category-type-input]');
    function updateFields() {
        var option = select.options[select.selectedIndex];
        var type = option ? option.dataset.categoryType : 'OTHER';
        typeInput.value = type;
        editor.querySelectorAll('[data-fields]').forEach(function (fields) {
            var active = fields.dataset.fields === type;
            fields.hidden = !active;
            fields.querySelectorAll('input').forEach(function (input) {
                input.disabled = !active;
            });
        });
    }
    select.addEventListener('change', updateFields);
    updateFields();
});
</script>
</body>
</html>