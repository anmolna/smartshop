package com.shopsmart.shop;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

/** Used by both the product page and the AI assistant. */
@Service
public class ProductSearch {
    private final ProductRepository products;

    public ProductSearch(ProductRepository products) {
        this.products = products;
    }

    public Page<Product> find(String q, String category, BigDecimal maxPrice, Pageable page) {
        return find(q, category, maxPrice, page, false);
    }

    /** The assistant also searches descriptions, where specs such as "i7" or "16 GB" are written. */
    public Page<Product> find(String q, String category, BigDecimal maxPrice, Pageable page, boolean inDescription) {
        List<Specification<Product>> filters = new ArrayList<>();
        if (q != null && !q.isBlank()) {
            // Every word must appear in the name, brand or category, so "apple laptops" matches.
            for (String word : q.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
                String like = "%" + word + "%";
                filters.add((p, query, cb) -> {
                    var match = cb.or(
                            cb.like(cb.lower(p.get("name")), like),
                            cb.like(cb.lower(p.get("brand")), like),
                            cb.like(cb.lower(p.get("category")), like));
                    return inDescription ? cb.or(match, cb.like(cb.lower(p.get("description")), like)) : match;
                });
            }
        }
        if (category != null && !category.isBlank()) {
            filters.add((p, query, cb) -> cb.equal(p.get("category"), category));
        }
        if (maxPrice != null) {
            filters.add((p, query, cb) -> cb.lessThanOrEqualTo(p.<BigDecimal>get("price"), maxPrice));
        }
        return products.findAll(Specification.allOf(filters), page);
    }
}
