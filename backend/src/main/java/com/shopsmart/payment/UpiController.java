package com.shopsmart.payment;

import com.shopsmart.auth.CurrentUser;
import com.shopsmart.shop.ShopService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * A real UPI QR that pays the shop owner directly, so it moves real money. A plain UPI link gives no
 * confirmation back, so the order is saved as not verified until the owner checks the bank statement.
 */
@RestController
@RequestMapping("/api/payments/upi")
public class UpiController {
    private final ShopService shop;
    private final String upiId;
    private final BigDecimal limit;

    public UpiController(ShopService shop, @Value("${app.upi-id:}") String upiId,
                         @Value("${app.upi-limit:10}") BigDecimal limit) {
        this.shop = shop;
        this.upiId = upiId.trim();
        this.limit = limit;
    }

    @GetMapping
    Map<String, String> link(@AuthenticationPrincipal CurrentUser me) {
        BigDecimal total = payable(me.id());
        return Map.of("uri", "upi://pay?pa=" + URLEncoder.encode(upiId, StandardCharsets.UTF_8).replace("%40", "@")
                + "&pn=ShopSmart&cu=INR&am=" + total.setScale(2).toPlainString(), "upiId", upiId);
    }

    @PostMapping
    Map<String, Long> paid(@Valid @RequestBody PaymentController.Begin body,
                           @AuthenticationPrincipal CurrentUser me) {
        payable(me.id());
        return Map.of("id", shop.checkoutUnverified(me.id(), body.address()));
    }

    private BigDecimal payable(Long userId) {
        if (upiId.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "UPI is not set up. Add UPI_ID.");
        }
        BigDecimal total = shop.cart(userId).total();
        if (total.signum() <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Your cart is empty");
        if (total.compareTo(limit) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Real UPI is limited to \u20b9" + limit.toPlainString() + " for testing");
        }
        return total;
    }
}
