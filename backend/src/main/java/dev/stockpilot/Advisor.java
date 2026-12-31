package dev.stockpilot;

import org.slf4j.*;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
class Advisor {
    private static final Logger log = LoggerFactory.getLogger(Advisor.class);
    private final ChatClient chat;
    private final boolean enabled;

    Advisor(ChatClient.Builder builder, @Value("${app.ai}") boolean enabled) {
        this.chat = builder.build();
        this.enabled = enabled;
    }

    record Advice(String source, String text, long reorder) {}

    Advice explain(InventoryService.Product p, int horizon) {
        var f = p.forecast();
        if (f.historyDays() == 0)
            return new Advice(
                    "New product",
                    "Sales history starts after the first UTC day closes. Only safety stock is used"
                        + " for now.",
                    f.reorder());
        String facts =
                """
                Stock on hand: %d. Safety stock: %d. Sales: %d units in %d days.
                Expected demand over %d days: %d. Recommended order: %d units.
                """
                        .formatted(
                                p.stock(),
                                p.safetyStock(),
                                f.sold(),
                                f.historyDays(),
                                horizon,
                                f.demand(),
                                f.reorder());
        if (enabled) {
            try {
                String text =
                        chat.prompt()
                                .system(
                                        """
Explain this inventory decision in two short plain English sentences.
Use only supplied facts. Do not recalculate, speculate, or propose a different order.
Explain whether stock covers projected sales plus the safety buffer.
""")
                                .user(facts)
                                .call()
                                .content();
                if (text != null && !text.isBlank())
                    return new Advice("Spring AI · Ollama", text.strip(), f.reorder());
            } catch (RuntimeException e) {
                log.warn(
                        "Using calculated advice because Ollama failed with {}",
                        e.getClass().getSimpleName());
            }
        }
        return new Advice(
                enabled ? "Calculated · Ollama unavailable" : "Calculated · AI off",
                facts,
                f.reorder());
    }
}
