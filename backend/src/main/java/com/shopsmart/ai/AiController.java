package com.shopsmart.ai;

import com.shopsmart.auth.CurrentUser;
import com.shopsmart.shop.Product;
import com.shopsmart.shop.ProductSearch;
import com.shopsmart.shop.ShopService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/ai")
public class AiController {
    public record Turn(@NotBlank String role, @NotBlank @Size(max = 4000) String text) {}
    public record Question(@NotBlank @Size(max = 500) String question,
                           @Size(max = 8) List<@Valid Turn> history) {}
    public record Answer(String answer, List<Product> products) {}

    private static final Logger log = LoggerFactory.getLogger(AiController.class);
    private static final String INSTRUCTIONS = """
            You are the shopping assistant of ShopSmart, an Indian online store. Prices are in rupees.
            Work out what the customer needs: product type, budget ("70k" means 70000) and required specs.
            Search the catalogue before recommending. Recommend at most 3 products, write each name exactly as
            the tool returns it, and give one short reason for each. Only state specs that the tool returned.
            If nothing matches, say so plainly, then search again with fewer limits and offer the closest options,
            saying which requirement they miss. If the request is too vague, ask one short question.
            You can also explain the store: use "Add to cart", open the Cart page, pick the delivery address on
            the map and place the order (cash on delivery). Past orders are on the Orders page.
            Reply in short plain text without markdown.
            """;

    private static final Pattern BUDGET = Pattern.compile(
            "(?:under|below|within|upto|up to|less than)\\s*(?:rs\\.?|\u20b9)?\\s*([0-9][0-9,]{0,9})\\s*(k|lakh)?");
    private static final Pattern KEYWORD = Pattern.compile("\\b(i[3579]|apple|samsung|dell|lenovo|asus)\\b");

    private final ExecutorService background = Executors.newVirtualThreadPerTaskExecutor();
    private final ChatClient chat;
    private final ProductSearch search;
    private final ShopService shop;
    private final Map<Long, Instant> lastCall = new ConcurrentHashMap<>();

    public AiController(ChatClient.Builder builder, ProductSearch search, ShopService shop) {
        this.chat = builder.build();
        this.search = search;
        this.shop = shop;
    }

    @PostMapping("/chat")
    ResponseEntity<?> ask(@Valid @RequestBody Question body, @AuthenticationPrincipal CurrentUser me) {
        Instant previous = lastCall.put(me.id(), Instant.now());
        if (previous != null && previous.isAfter(Instant.now().minusSeconds(3))) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Wait a few seconds");
        }
        List<Message> history = body.history() == null ? List.of() : body.history().stream()
                .map(t -> t.role().equals("assistant")
                        ? (Message) new AssistantMessage(t.text()) : new UserMessage(t.text()))
                .toList();
        var tools = new ShopTools(search, shop, me.id());
        // A slow or unreachable AI service must never leave the page waiting for ever.
        var pending = CompletableFuture.supplyAsync(() -> chat.prompt()
                .system(INSTRUCTIONS)
                .messages(history)
                .user(u -> u.text("{q}").param("q", body.question()))
                .tools(tools)
                .call()
                .content(), background);
        try {
            String answer = pending.get(45, TimeUnit.SECONDS);
            if (answer == null) return fallback(body.question());
            return ResponseEntity.ok(new Answer(answer, tools.mentionedIn(answer)));
        } catch (TimeoutException e) {
            pending.cancel(true);
            log.warn("Assistant request failed: no reply from the AI service within 45 seconds");
        } catch (ExecutionException e) {
            log.warn("Assistant request failed", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return fallback(body.question());
    }

    /** Plain catalogue search for when the AI service fails: understands a budget, a product type and a few keywords. */
    private ResponseEntity<?> fallback(String question) {
        String text = question.toLowerCase(Locale.ROOT);
        String category = text.contains("laptop") ? "laptops"
                : text.contains("tablet") ? "tablets"
                : text.matches("(?s).*\\b(phone|mobile|smartphone)s?\\b.*") ? "smartphones" : null;
        List<String> words = new ArrayList<>();
        var keyword = KEYWORD.matcher(text);
        while (keyword.find()) words.add(keyword.group(1));
        BigDecimal budget = null;
        var amount = BUDGET.matcher(text);
        if (amount.find()) {
            budget = new BigDecimal(amount.group(1).replace(",", ""));
            if ("k".equals(amount.group(2))) budget = budget.multiply(BigDecimal.valueOf(1_000));
            if ("lakh".equals(amount.group(2))) budget = budget.multiply(BigDecimal.valueOf(100_000));
        }
        if (category == null && words.isEmpty()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("message",
                    "The AI service did not answer. Try naming a product, e.g. \"i7 laptop under 70k\"."));
        }
        List<Product> matches = search.find(String.join(" ", words), category, budget,
                PageRequest.of(0, 3, Sort.by("price").descending()), true).getContent();
        String reply = matches.isEmpty()
                ? "The AI service did not answer, and a basic catalogue search found nothing for that."
                : "The AI service did not answer, so these come from a basic catalogue search.";
        return ResponseEntity.ok(new Answer(reply, matches));
    }
}
