package com.pricescout.model;

import java.sql.Timestamp;

public class AdminUser {
    private final int userId;
    private final String name;
    private final String email;
    private final String role;
    private final String accountStatus;
    private final Timestamp createdAt;

    public AdminUser(int userId, String name, String email, String role, String accountStatus, Timestamp createdAt) {
        this.userId = userId;
        this.name = name;
        this.email = email;
        this.role = role;
        this.accountStatus = accountStatus;
        this.createdAt = createdAt;
    }

    public int getUserId() { return userId; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getRole() { return role; }
    public String getAccountStatus() { return accountStatus; }
    public Timestamp getCreatedAt() { return createdAt; }
    public boolean isSuspended() { return "SUSPENDED".equals(accountStatus); }
}