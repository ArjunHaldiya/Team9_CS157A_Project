package com.pricescout.model;

public class AdminCategory {
    private final int categoryId;
    private final String name;
    private final String categoryType;

    public AdminCategory(int categoryId, String name, String categoryType) {
        this.categoryId = categoryId;
        this.name = name;
        this.categoryType = categoryType;
    }

    public int getCategoryId() { return categoryId; }
    public String getName() { return name; }
    public String getCategoryType() { return categoryType; }
}