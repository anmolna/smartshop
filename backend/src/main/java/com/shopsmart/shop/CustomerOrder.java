package com.shopsmart.shop;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "orders")
public class CustomerOrder {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private BigDecimal total;
    private String status = "PLACED";
    private String delivery = "PROCESSING";
    private String address;
    private Instant createdAt = Instant.now();

    protected CustomerOrder() {}

    public CustomerOrder(Long userId, BigDecimal total, String address) {
        this.userId = userId;
        this.total = total;
        this.address = address;
    }

    public void markPaid() { this.status = "PAID"; }

    public void markDemoPaid() { this.status = "DEMO PAID"; }

    public void markUnverified() { this.status = "NOT VERIFIED"; }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public BigDecimal getTotal() { return total; }
    public String getStatus() { return status; }
    public String getDelivery() { return delivery; }
    public String getAddress() { return address; }
    public Instant getCreatedAt() { return createdAt; }
}
