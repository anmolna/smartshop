package com.shopsmart.payment;

import com.shopsmart.shop.ShopService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

/** Razorpay Standard Checkout. Test keys only, so this project can never charge real money. */
@Service
public class PaymentService {
    public record Start(String keyId, String orderId, long amount) {}
    record RazorpayOrder(String id) {}

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final ShopService shop;
    private final String keyId;
    private final String keySecret;

    public PaymentService(PaymentRepository payments, ShopService shop,
                          @Value("${app.razorpay.key-id:}") String keyId,
                          @Value("${app.razorpay.key-secret:}") String keySecret) {
        this.payments = payments;
        this.shop = shop;
        this.keyId = keyId.trim();
        this.keySecret = keySecret.trim();
    }

    /** The amount always comes from the cart in the database, never from the browser. */
    public Start start(Long userId, String address) {
        if (!keyId.startsWith("rzp_test_") || keySecret.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Online payment is not set up. Add Razorpay test keys, or use cash on delivery.");
        }
        BigDecimal total = shop.cart(userId).total();
        if (total.signum() <= 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Your cart is empty");
        long paise = total.movePointRight(2).longValueExact();
        var http = new SimpleClientHttpRequestFactory();
        http.setConnectTimeout(Duration.ofSeconds(5));
        http.setReadTimeout(Duration.ofSeconds(20));
        RazorpayOrder created;
        try {
            created = RestClient.builder().requestFactory(http).build().post()
                    .uri("https://api.razorpay.com/v1/orders")
                    .headers(h -> h.setBasicAuth(keyId, keySecret))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("amount", paise, "currency", "INR"))
                    .retrieve().body(RazorpayOrder.class);
        } catch (RestClientException e) {
            log.warn("Razorpay order failed: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Razorpay could not start the payment");
        }
        payments.save(new Payment(userId, created.id(), total, address));
        return new Start(keyId, created.id(), paise);
    }

    @Transactional
    public Long confirm(Long userId, String razorpayOrderId, String paymentId, String signature) {
        Payment payment = payments.findByRazorpayOrderId(razorpayOrderId)
                .filter(p -> p.getUserId().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));
        if (!validSignature(payment.getRazorpayOrderId() + "|" + paymentId, signature)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment could not be verified");
        }
        if (payment.getOrderId() != null) return payment.getOrderId();
        if (shop.cart(userId).total().compareTo(payment.getAmount()) != 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Your cart changed during payment, so no order was placed");
        }
        Long orderId = shop.checkoutPaid(userId, payment.getAddress());
        payment.complete(paymentId, orderId);
        return orderId;
    }

    private boolean validSignature(String data, String signature) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(keySecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
