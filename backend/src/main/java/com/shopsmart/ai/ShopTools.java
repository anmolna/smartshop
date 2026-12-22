package com.shopsmart.ai;

import com.shopsmart.shop.Product;
import com.shopsmart.shop.ProductSearch;
import com.shopsmart.shop.ShopService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/** The user id is fixed by the server, so no prompt can read another customer's orders. */
class ShopTools {
    record Item(String name, String brand, String category, BigDecimal price, int stock, BigDecimal rating,
                String details) {}
    /** No delivery address: the model does not need it. */
    record PastOrder(Long id, BigDecimal total, String status, Instant placedAt, List<String> items) {}

    private final ProductSearch search;
    private final ShopService shop;
    private final Long userId;
    private final Map<Long, Product> found = new LinkedHashMap<>();

    ShopTools(ProductSearch search, ShopService shop, Long userId) {
        this.search = search;
        this.shop = shop;
        this.userId = userId;
    }

    @Tool(description = "Search the catalogue, cheapest first. Returns at most 20 products with their specifications.")
    List<Item> searchProducts(
            @ToolParam(required = false, description = "Keywords that must all appear in the name, brand or "
                    + "specifications, e.g. i7 or apple. Leave empty to browse a whole category.") String words,
            @ToolParam(required = false, description = "Exact slug such as laptops, smartphones, mobile-accessories, "
                    + "tablets, mens-shoes, furniture, groceries") String category,
            @ToolParam(required = false, description = "Highest price in rupees") BigDecimal maxPrice) {
        var page = PageRequest.of(0, 20, Sort.by("price"));
        return search.find(words, category, maxPrice, page, true).stream().map(p -> {
            found.put(p.getId(), p);
            String details = p.getDescription();
            return new Item(p.getName(), p.getBrand(), p.getCategory(), p.getPrice(), p.getStock(), p.getRating(),
                    details.length() > 300 ? details.substring(0, 300) : details);
        }).toList();
    }

    @Tool(description = "The signed-in user's past orders")
    List<PastOrder> myOrders() {
        return shop.orders(userId).stream().limit(5)
                .map(o -> new PastOrder(o.id(), o.total(), o.status(), o.createdAt(),
                        o.items().stream().map(Object::toString).toList()))
                .toList();
    }

    /** The products the answer actually names, so the page can show them with "Add to cart" buttons. */
    List<Product> mentionedIn(String answer) {
        return found.values().stream().filter(p -> answer.contains(p.getName())).limit(4).toList();
    }
}
