package com.shopsmart.shop;

import com.shopsmart.audit.AuditService;
import com.shopsmart.auth.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    public record NewProduct(@NotBlank @Size(max = 200) String name,
                             @NotBlank @Size(max = 1000) String description,
                             @NotBlank @Size(max = 50) String category,
                             @NotBlank @Size(max = 50) String brand,
                             @NotNull @DecimalMin("1") @Digits(integer = 8, fraction = 2) BigDecimal price,
                             @Min(0) int stock) {}
    public record StockUpdate(@NotNull @Min(0) @Max(100000) Integer stock) {}
    public record PageView(List<Product> items, int page, int totalPages, long total) {}

    private final ProductRepository products;
    private final ProductSearch search;
    private final AuditService audit;

    public ProductController(ProductRepository products, ProductSearch search, AuditService audit) {
        this.products = products;
        this.search = search;
        this.audit = audit;
    }

    @GetMapping
    PageView list(@RequestParam(required = false) String q,
                  @RequestParam(required = false) String category,
                  @RequestParam(required = false) BigDecimal maxPrice,
                  @RequestParam(defaultValue = "") String sort,
                  @RequestParam(defaultValue = "0") int page) {
        // Only these sort orders are allowed; raw column names from the client are never used.
        Sort order = switch (sort) {
            case "price_asc" -> Sort.by("price").ascending();
            case "price_desc" -> Sort.by("price").descending();
            default -> Sort.by("id").ascending();
        };
        var result = search.find(q, category, maxPrice, PageRequest.of(Math.max(page, 0), 24, order));
        return new PageView(result.getContent(), result.getNumber(), result.getTotalPages(), result.getTotalElements());
    }

    @GetMapping("/categories")
    List<String> categories() {
        return products.categories();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    Product add(@Valid @RequestBody NewProduct p, @AuthenticationPrincipal CurrentUser me) {
        Product saved = products.save(
                new Product(p.name(), p.description(), p.category(), p.brand(), p.price(), p.stock()));
        audit.record(me.id(), "PRODUCT_ADDED", "product:" + saved.getId());
        return saved;
    }

    @PatchMapping("/{id}/stock")
    @PreAuthorize("hasRole('ADMIN')")
    Product setStock(@PathVariable Long id, @Valid @RequestBody StockUpdate body,
                     @AuthenticationPrincipal CurrentUser me) {
        Product product = products.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
        product.setStock(body.stock());
        Product saved = products.save(product);
        audit.record(me.id(), "STOCK_SET_" + body.stock(), "product:" + id);
        return saved;
    }
}
