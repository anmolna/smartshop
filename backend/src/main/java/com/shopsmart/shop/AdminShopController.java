package com.shopsmart.shop;

import com.shopsmart.auth.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminShopController {
    public record LowStock(Long id, String name, int stock) {}
    public record Summary(int customers, int orders, BigDecimal orderValue, List<LowStock> lowStock) {}
    public record Delivery(@NotNull @Pattern(regexp = "SHIPPED|DELIVERED|CANCELLED") String delivery) {}

    private final JdbcClient db;
    private final ShopService shop;

    public AdminShopController(JdbcClient db, ShopService shop) {
        this.db = db;
        this.shop = shop;
    }

    @GetMapping("/summary")
    Summary summary() {
        int customers = db.sql("SELECT count(*) FROM users WHERE role <> 'ADMIN'").query(Integer.class).single();
        int orders = db.sql("SELECT count(*) FROM orders WHERE delivery <> 'CANCELLED'").query(Integer.class).single();
        BigDecimal value = db.sql("SELECT coalesce(sum(total), 0) FROM orders WHERE delivery <> 'CANCELLED'")
                .query(BigDecimal.class).single();
        List<LowStock> low = db.sql("SELECT id, name, stock FROM products WHERE stock <= 5 ORDER BY stock, id LIMIT 20")
                .query((rs, n) -> new LowStock(rs.getLong("id"), rs.getString("name"), rs.getInt("stock")))
                .list();
        return new Summary(customers, orders, value, low);
    }

    @GetMapping("/orders")
    List<ShopService.AdminOrder> orders() {
        Map<Long, String> names = new HashMap<>();
        db.sql("SELECT id, name FROM users").query(rs -> {
            names.put(rs.getLong("id"), rs.getString("name"));
        });
        return shop.recentOrders(names);
    }

    @PatchMapping("/orders/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void move(@PathVariable Long id, @Valid @RequestBody Delivery body, @AuthenticationPrincipal CurrentUser me) {
        shop.setDelivery(me.id(), id, body.delivery());
    }
}
