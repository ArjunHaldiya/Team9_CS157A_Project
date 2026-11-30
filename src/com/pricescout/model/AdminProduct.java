package com.pricescout.model;

public class AdminProduct {
    private final int productId;
    private final String name;
    private final String description;
    private final String imageUrl;
    private final int categoryId;
    private final String categoryName;
    private final String categoryType;
    private final String brand;
    private final String modelNumber;
    private final Integer warrantyMonths;
    private final String material;
    private final String dimensions;
    private final String author;
    private final String isbn;
    private final String publisher;

    public AdminProduct(int productId, String name, String description, String imageUrl,
                        int categoryId, String categoryName, String categoryType, String brand,
                        String modelNumber, Integer warrantyMonths, String material, String dimensions,
                        String author, String isbn, String publisher) {
        this.productId = productId;
        this.name = name;
        this.description = description;
        this.imageUrl = imageUrl;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.categoryType = categoryType;
        this.brand = brand;
        this.modelNumber = modelNumber;
        this.warrantyMonths = warrantyMonths;
        this.material = material;
        this.dimensions = dimensions;
        this.author = author;
        this.isbn = isbn;
        this.publisher = publisher;
    }

    public int getProductId() { return productId; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getImageUrl() { return imageUrl; }
    public int getCategoryId() { return categoryId; }
    public String getCategoryName() { return categoryName; }
    public String getCategoryType() { return categoryType; }
    public String getBrand() { return brand; }
    public String getModelNumber() { return modelNumber; }
    public Integer getWarrantyMonths() { return warrantyMonths; }
    public String getMaterial() { return material; }
    public String getDimensions() { return dimensions; }
    public String getAuthor() { return author; }
    public String getIsbn() { return isbn; }
    public String getPublisher() { return publisher; }
}