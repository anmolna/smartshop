package com.shopsmart.shop;

import com.shopsmart.audit.AuditService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class ShopService {
    public record CartLine(Long productId, String name, BigDecimal price, int quantity) {}
    public record Cart(List<CartLine> lines, BigDecimal total) {}
    public record Line(String name, BigDecimal price, int quantity) {}
    public record OrderView(Long id, BigDecimal total, String status, String delivery, String address,
                            Instant createdAt,
                            List<Line> items) {}

    private final CartRepository carts;
    private final ProductRepository products;
    private final OrderRepository orders;
    private final OrderItemRepository orderItems;
    private final AuditService audit;

    public ShopService(CartRepository carts, ProductRepository products, OrderRepository orders,
                       OrderItemRepository orderItems, AuditService audit) {
        this.carts = carts;
        this.products = products;
        this.orders = orders;
        this.orderItems = orderItems;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Cart cart(Long userId) {
        List<CartLine> lines = carts.findByUserIdOrderByProductId(userId).stream().map(item -> {
            Product p = product(item.getProductId());
            return new CartLine(p.getId(), p.getName(), p.getPrice(), item.getQuantity());
        }).toList();
        BigDecimal total = lines.stream()
                .map(l -> l.price().multiply(BigDecimal.valueOf(l.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Cart(lines, total);
    }

    /** Sets the quantity of one product; 0 removes it. */
    public Cart setQuantity(Long userId, Long productId, int quantity) {
        var existing = carts.findByUserIdAndProductId(userId, productId);
        if (quantity == 0) {
            existing.ifPresent(carts::delete);
        } else {
            product(productId);
            CartItem item = existing.orElseGet(() -> new CartItem(userId, productId, quantity));
            item.setQuantity(quantity);
            carts.save(item);
        }
        carts.flush();
        return cart(userId);
    }

    /** One transaction: if any item is out of stock, nothing is reserved and no order is created. */
    public Long checkout(Long userId, String address) {
        List<CartItem> items = carts.findByUserIdOrderByProductId(userId); // fixed order avoids deadlocks
        if (items.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Your cart is empty");
        Cart cart = cart(userId); // prices come from the database, never from the browser
        for (CartLine line : cart.lines()) {
            if (products.reserve(line.productId(), line.quantity()) == 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Not enough stock for " + line.name());
            }
        }
        CustomerOrder order = orders.save(new CustomerOrder(userId, cart.total(), address));
        for (CartLine line : cart.lines()) {
            orderItems.save(new OrderItem(order.getId(), line.productId(), line.name(), line.price(), line.quantity()));
        }
        carts.deleteAll(items);
        audit.record(userId, "ORDER_PLACED", "order:" + order.getId());
        return order.getId();
    }

    /** A pretend payment for showing the project: no money moves, and the order says so. */
    public Long checkoutDemo(Long userId, String address) {
        Long id = checkout(userId, address);
        orders.findById(id).orElseThrow().markDemoPaid();
        return id;
    }

    /** The customer says they paid by UPI; nothing has confirmed it yet. */
    public Long checkoutUnverified(Long userId, String address) {
        Long id = checkout(userId, address);
        orders.findById(id).orElseThrow().markUnverified();
        return id;
    }

    public Long checkoutPaid(Long userId, String address) {
        Long id = checkout(userId, address);
        orders.findById(id).orElseThrow().markPaid();
        return id;
    }

    @Transactional(readOnly = true)
    public List<OrderView> orders(Long userId) {
        return views(orders.findTop50ByUserIdOrderByIdDesc(userId));
    }

    public record AdminOrder(String customer, OrderView order) {}

    @Transactional(readOnly = true)
    public List<AdminOrder> recentOrders(Map<Long, String> names) {
        List<CustomerOrder> recent = orders.findTop50ByOrderByIdDesc();
        List<OrderView> views = views(recent);
        return java.util.stream.IntStream.range(0, recent.size())
                .mapToObj(i -> new AdminOrder(names.get(recent.get(i).getUserId()), views.get(i)))
                .toList();
    }

    /** PROCESSING -> SHIPPED -> DELIVERED. Only an order that has not shipped can be cancelled. */
    public void setDelivery(Long adminId, Long orderId, String next) {
        String from = next.equals("DELIVERED") ? "SHIPPED" : "PROCESSING";
        if (orders.move(orderId, from, next) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order cannot move to " + next + " now");
        }
        if (next.equals("CANCELLED")) {
            orderItems.findByOrderIdIn(List.of(orderId))
                    .forEach(i -> products.restock(i.getProductId(), i.getQuantity()));
        }
        audit.record(adminId, "ORDER_" + next, "order:" + orderId);
    }

    private List<OrderView> views(List<CustomerOrder> mine) {
        Map<Long, List<Line>> lines = orderItems.findByOrderIdIn(mine.stream().map(CustomerOrder::getId).toList())
                .stream().collect(Collectors.groupingBy(OrderItem::getOrderId, Collectors.mapping(
                        i -> new Line(i.getProductName(), i.getPrice(), i.getQuantity()), Collectors.toList())));
        return mine.stream()
                .map(o -> new OrderView(o.getId(), o.getTotal(), o.getStatus(), o.getDelivery(), o.getAddress(),
                        o.getCreatedAt(),
                        lines.getOrDefault(o.getId(), new ArrayList<>())))
                .toList();
    }

    private Product product(Long id) {
        return products.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }
}
