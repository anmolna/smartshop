package com.shopsmart.payment;

import com.shopsmart.auth.CurrentUser;
import com.shopsmart.shop.ShopService;
import jakarta.validation.Valid;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/**
 * Pretend QR payment for showing the project. Scanning the code with a phone camera opens a page on this
 * computer and places the order. No money is involved. Set app.demo-payments=false before deploying.
 */
@RestController
public class DemoPayController {
    private static final class Pending {
        final Long userId;
        final String address;
        final Instant expires = Instant.now().plusSeconds(300);
        volatile Long orderId;

        Pending(Long userId, String address) {
            this.userId = userId;
            this.address = address;
        }
    }

    private final Map<String, Pending> pending = new ConcurrentHashMap<>();
    private final ShopService shop;
    private final boolean enabled;
    private final int port;

    public DemoPayController(ShopService shop, @Value("${app.demo-payments:true}") boolean enabled,
                             @Value("${server.port:8081}") int port) {
        this.shop = shop;
        this.enabled = enabled;
        this.port = port;
    }

    @PostMapping("/api/payments/demo/start")
    Map<String, String> start(@Valid @RequestBody PaymentController.Begin body,
                              @AuthenticationPrincipal CurrentUser me) {
        if (!enabled) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Demo payments are off");
        pending.values().removeIf(p -> p.expires.isBefore(Instant.now()));
        String token = UUID.randomUUID().toString();
        pending.put(token, new Pending(me.id(), body.address()));
        return Map.of("token", token, "url", "http://" + localAddress() + ":" + port + "/demo-pay/" + token);
    }

    @GetMapping("/api/payments/demo/{token}")
    Map<String, Boolean> status(@PathVariable String token, @AuthenticationPrincipal CurrentUser me) {
        Pending p = pending.get(token);
        return Map.of("paid", p != null && p.userId.equals(me.id()) && p.orderId != null);
    }

    /** Opened by the phone. Not signed in: the random, short-lived token is what identifies the payment. */
    @GetMapping("/demo-pay/{token}")
    ResponseEntity<String> scanned(@PathVariable String token) {
        Pending p = enabled ? pending.get(token) : null;
        if (p == null || p.expires.isBefore(Instant.now())) return page("This demo QR has expired.");
        synchronized (p) {
            if (p.orderId == null) {
                try {
                    p.orderId = shop.checkoutDemo(p.userId, p.address);
                } catch (ResponseStatusException e) {
                    return page("Could not place the order: " + e.getReason());
                }
            }
        }
        return page("&#9989; Success!<br><small>Demo payment. No money was taken.</small>");
    }

    private static ResponseEntity<String> page(String message) {
        return ResponseEntity.ok().header("Content-Type", "text/html;charset=UTF-8").body("""
                <!doctype html><meta name="viewport" content="width=device-width,initial-scale=1">
                <title>ShopSmart demo</title>
                <body style="font-family:sans-serif;text-align:center;padding-top:30vh">
                <h1>%s</h1>""".formatted(message));
    }

    /** This computer's address on the local network. Connecting a UDP socket sends nothing. */
    private static String localAddress() {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(new InetSocketAddress("8.8.8.8", 53));
            return socket.getLocalAddress().getHostAddress();
        } catch (Exception e) {
            try {
                return InetAddress.getLocalHost().getHostAddress();
            } catch (Exception ignored) {
                return "localhost";
            }
        }
    }
}
