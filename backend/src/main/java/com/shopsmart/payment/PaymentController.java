package com.shopsmart.payment;

import com.shopsmart.auth.CurrentUser;
import com.shopsmart.shop.ShopService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    public record Begin(@NotBlank @Size(max = 500) String address) {}
    public record Confirm(@NotBlank String razorpay_order_id, @NotBlank String razorpay_payment_id,
                          @NotBlank String razorpay_signature) {}

    private final PaymentService payments;

    private final ShopService shop;
    private final boolean demoEnabled;

    public PaymentController(PaymentService payments, ShopService shop,
                             @Value("${app.demo-payments:true}") boolean demoEnabled) {
        this.payments = payments;
        this.shop = shop;
        this.demoEnabled = demoEnabled;
    }

    /** Set app.demo-payments=false before deploying: these orders are free. */
    @PostMapping("/demo")
    Map<String, Long> demo(@Valid @RequestBody Begin body, @AuthenticationPrincipal CurrentUser me) {
        if (!demoEnabled) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Demo payments are off");
        return Map.of("id", shop.checkoutDemo(me.id(), body.address()));
    }

    @PostMapping("/start")
    PaymentService.Start start(@Valid @RequestBody Begin body, @AuthenticationPrincipal CurrentUser me) {
        return payments.start(me.id(), body.address());
    }

    @PostMapping("/confirm")
    Map<String, Long> confirm(@Valid @RequestBody Confirm body, @AuthenticationPrincipal CurrentUser me) {
        return Map.of("id", payments.confirm(me.id(), body.razorpay_order_id(), body.razorpay_payment_id(),
                body.razorpay_signature()));
    }
}
