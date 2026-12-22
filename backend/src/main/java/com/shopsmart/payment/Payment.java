package com.shopsmart.payment;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "payments")
public class Payment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private String razorpayOrderId;
    private String razorpayPaymentId;
    private BigDecimal amount;
    private String address;
    private Long orderId;

    protected Payment() {}

    public Payment(Long userId, String razorpayOrderId, BigDecimal amount, String address) {
        this.userId = userId;
        this.razorpayOrderId = razorpayOrderId;
        this.amount = amount;
        this.address = address;
    }

    public void complete(String paymentId, Long shopOrderId) {
        this.razorpayPaymentId = paymentId;
        this.orderId = shopOrderId;
    }

    public Long getUserId() { return userId; }
    public String getRazorpayOrderId() { return razorpayOrderId; }
    public BigDecimal getAmount() { return amount; }
    public String getAddress() { return address; }
    public Long getOrderId() { return orderId; }
}
