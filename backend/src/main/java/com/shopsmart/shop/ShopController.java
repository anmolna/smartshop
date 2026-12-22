package com.shopsmart.shop;

import com.shopsmart.auth.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ShopController {
    public record Quantity(@Min(0) @Max(10) int quantity) {}
    public record Checkout(@NotBlank @Size(max = 500) String address) {}

    private final ShopService shop;

    public ShopController(ShopService shop) {
        this.shop = shop;
    }

    @GetMapping("/cart")
    ShopService.Cart cart(@AuthenticationPrincipal CurrentUser me) {
        return shop.cart(me.id());
    }

    @PutMapping("/cart/{productId}")
    ShopService.Cart set(@PathVariable Long productId, @Valid @RequestBody Quantity body,
                         @AuthenticationPrincipal CurrentUser me) {
        return shop.setQuantity(me.id(), productId, body.quantity());
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Long> checkout(@Valid @RequestBody Checkout body, @AuthenticationPrincipal CurrentUser me) {
        return Map.of("id", shop.checkout(me.id(), body.address()));
    }

    @GetMapping("/orders")
    List<ShopService.OrderView> orders(@AuthenticationPrincipal CurrentUser me) {
        return shop.orders(me.id());
    }
}
