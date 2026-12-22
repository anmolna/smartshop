package com.shopsmart.shop;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;

/**
 * Loads the catalogue from the free DummyJSON test API, once. If the download fails the app still starts
 * with the products it already has, and tries again on the next start.
 */
@Component
public class CatalogImporter implements ApplicationRunner {
    record Item(String title, String description, String category, String brand, BigDecimal price,
                Integer stock, String thumbnail, BigDecimal rating, String warrantyInformation,
                String shippingInformation, String returnPolicy) {}
    record Catalog(List<Item> products) {}

    private static final Logger log = LoggerFactory.getLogger(CatalogImporter.class);
    private static final BigDecimal RUPEES_PER_DOLLAR = BigDecimal.valueOf(90); // fixed demo rate
    private static final List<String> FIRST = List.of("smartphones", "laptops", "mobile-accessories", "tablets");

    private final ProductRepository products;
    private final TransactionTemplate transaction;
    private final boolean enabled;
    private final String url;

    public CatalogImporter(ProductRepository products, TransactionTemplate transaction,
                           @Value("${app.import-catalog:true}") boolean enabled,
                           @Value("${app.catalog-url:https://dummyjson.com/products?limit=0}") String url) {
        this.products = products;
        this.transaction = transaction;
        this.enabled = enabled;
        this.url = url;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled || products.existsByImageUrlIsNotNull()) {
            return;
        }
        try {
            var http = new SimpleClientHttpRequestFactory();
            http.setConnectTimeout(Duration.ofSeconds(5));
            http.setReadTimeout(Duration.ofSeconds(20));
            Catalog catalog = RestClient.builder().requestFactory(http).build()
                    .get().uri(url).retrieve().body(Catalog.class);
            if (catalog == null || catalog.products() == null || catalog.products().isEmpty()) {
                log.warn("Catalogue download returned no products");
                return;
            }
            List<Item> items = new ArrayList<>(catalog.products());
            items.sort(Comparator.comparingInt((Item i) -> {
                int position = FIRST.indexOf(i.category());
                return position < 0 ? FIRST.size() : position;
            }));
            transaction.executeWithoutResult(status -> {
                products.deleteDemoProducts();
                products.saveAll(items.stream().map(CatalogImporter::toProduct).toList());
            });
            log.info("Imported {} products", items.size());
        } catch (RuntimeException e) {
            log.warn("Could not import the catalogue: {}", e.getMessage());
        }
    }

    private static Product toProduct(Item i) {
        String details = String.join(" | ", present(i.description(), ""), present(i.warrantyInformation(), "No warranty"),
                present(i.shippingInformation(), "Standard shipping"), present(i.returnPolicy(), "No returns"));
        BigDecimal price = i.price().multiply(RUPEES_PER_DOLLAR).setScale(0, RoundingMode.HALF_UP).max(BigDecimal.ONE);
        return new Product(cut(i.title(), 200), cut(details, 1000), cut(i.category(), 50),
                cut(present(i.brand(), "Generic"), 50), price, i.stock() == null ? 0 : i.stock(),
                i.thumbnail(), i.rating());
    }

    private static String present(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String cut(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
