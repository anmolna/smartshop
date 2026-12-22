package com.shopsmart.shop;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/customers")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCustomerController {
    public record CustomerSummary(Long id, String name, String email, int orders, BigDecimal total) {}

    private final JdbcClient db;
    private final ShopService shop;

    public AdminCustomerController(JdbcClient db, ShopService shop) {
        this.db = db;
        this.shop = shop;
    }

    /** Everyone who is not an admin, with how much they have ordered. */
    @GetMapping
    List<CustomerSummary> customers() {
        return db.sql("""
                SELECT u.id, u.name, u.email, count(o.id) AS orders, coalesce(sum(o.total), 0) AS total
                FROM users u LEFT JOIN orders o ON o.user_id = u.id
                WHERE u.role <> 'ADMIN'
                GROUP BY u.id, u.name, u.email
                ORDER BY u.name, u.id""")
                .query((rs, n) -> new CustomerSummary(rs.getLong("id"), rs.getString("name"), rs.getString("email"),
                        rs.getInt("orders"), rs.getBigDecimal("total")))
                .list();
    }

    @GetMapping("/{id}/orders")
    List<ShopService.OrderView> history(@PathVariable Long id) {
        return shop.orders(id);
    }
}
