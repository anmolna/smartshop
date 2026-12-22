package com.shopsmart.shop;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String name;
    private String description;
    private String category;
    private String brand;
    private BigDecimal price;
    private int stock;
    private String imageUrl;
    private BigDecimal rating;

    protected Product() {}

    public Product(String name, String description, String category, String brand, BigDecimal price, int stock) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.brand = brand;
        this.price = price;
        this.stock = stock;
    }

    public Product(String name, String description, String category, String brand, BigDecimal price, int stock,
                   String imageUrl, BigDecimal rating) {
        this(name, description, category, brand, price, stock);
        this.imageUrl = imageUrl;
        this.rating = rating;
    }

    public String getImageUrl() { return imageUrl; }
    public BigDecimal getRating() { return rating; }
    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getCategory() { return category; }
    public String getBrand() { return brand; }
    public BigDecimal getPrice() { return price; }
    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }
}
