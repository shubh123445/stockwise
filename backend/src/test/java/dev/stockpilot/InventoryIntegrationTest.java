package dev.stockpilot;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

@SpringBootTest(properties = {"app.seed=false", "app.ai=false"})
@EnabledIfEnvironmentVariable(named = "RUN_DB_TESTS", matches = "true")
class InventoryIntegrationTest {
    @Autowired InventoryService inventory;

    @Test
    void onlyOneBuyerCanTakeLastUnit() throws Exception {
        String sku = UUID.randomUUID().toString().substring(0, 18);
        long id = inventory.create(new InventoryService.NewProduct(sku, "Test", "Lab", 1, 3));
        var sale = new InventoryService.Change(InventoryService.Kind.SALE, 1);
        var gate = new CyclicBarrier(2);
        Callable<Integer> buy =
                () -> {
                    gate.await(5, TimeUnit.SECONDS);
                    try {
                        inventory.move(id, sale);
                        return 204;
                    } catch (ResponseStatusException ex) {
                        return ex.getStatusCode().value();
                    }
                };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var results = pool.invokeAll(List.of(buy, buy));
            var codes = List.of(results.get(0).get(), results.get(1).get());
            assertTrue(codes.containsAll(List.of(204, 409)));
        }
        assertEquals(0, inventory.find(id, 7).stock());
        var dashboard = inventory.dashboard(7);
        assertEquals(28, dashboard.history().size());
        assertEquals(
                1,
                dashboard.movements().stream()
                        .filter(m -> m.sku().equalsIgnoreCase(sku) && m.kind().equals("SALE"))
                        .count());
        inventory.snapshot();
        inventory.archive(id);
        assertThrows(ResponseStatusException.class, () -> inventory.find(id, 7));
    }
}
