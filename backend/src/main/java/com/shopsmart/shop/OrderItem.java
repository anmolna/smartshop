package com.shopsmart.shop;

import jakarta.persistence.*;
import java.math.BigDecimal;

/** Name and price are copied, so old orders do not change when the catalogue does. */
@Entity
@Table(name = "order_items")
public class OrderItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long orderId;
    private Long productId;
    private String productName;
    private BigDecimal price;
    private int quantity;

    protected OrderItem() {}

    public OrderItem(Long orderId, Long productId, String productName, BigDecimal price, int quantity) {
        this.orderId = orderId;
        this.productId = productId;
        this.productName = productName;
        this.price = price;
        this.quantity = quantity;
    }

    public Long getProductId() { return productId; }
    public Long getOrderId() { return orderId; }
    public String getProductName() { return productName; }
    public BigDecimal getPrice() { return price; }
    public int getQuantity() { return quantity; }
}
