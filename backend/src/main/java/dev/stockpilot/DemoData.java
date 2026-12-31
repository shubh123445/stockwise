package dev.stockpilot;

import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.Random;

@Component
@ConditionalOnProperty(name = "app.seed", havingValue = "true")
class DemoData implements ApplicationRunner {
    private final JdbcClient db;
    private final Clock clock;

    DemoData(JdbcClient db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    record Item(String sku, String name, String category, int stock, int safety, int daily) {}

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (db.sql("select count(*) from products").query(Long.class).single() > 0) return;
        var random = new Random(17);
        var today = LocalDate.now(clock);
        Item[] items = {
            new Item("AU-101", "Studio headphones", "Audio", 32, 12, 6),
            new Item("KB-204", "Mechanical keyboard", "Peripherals", 98, 15, 5),
            new Item("AC-312", "USB-C hub", "Accessories", 6, 10, 4),
            new Item("MS-408", "Wireless mouse", "Peripherals", 142, 20, 9),
            new Item("AU-504", "Mini speaker", "Audio", 45, 8, 3),
            new Item("AC-620", "Laptop stand", "Accessories", 0, 10, 2),
            new Item("CB-754", "Braided USB-C cable", "Accessories", 320, 35, 12),
            new Item("DP-816", "Desk lamp", "Workspace", 63, 8, 3),
            new Item("AU-920", "Conference microphone", "Audio", 28, 5, 2),
            new Item("DP-955", "Felt desk mat", "Workspace", 74, 10, 4)
        };
        for (var item : items) {
            var start = today.minusDays(28);
            long id =
                    db.sql(
                                    """
insert into products(sku,name,category,stock,safety_stock,tracked_from)
values(?,?,?,?,?,?) returning id
""")
                            .params(
                                    item.sku,
                                    item.name,
                                    item.category,
                                    item.stock,
                                    item.safety,
                                    start)
                            .query(Long.class)
                            .single();
            int opening = item.stock;
            for (int i = 0; i < 28; i++) {
                int units = Math.max(0, item.daily + random.nextInt(5) - 2 + (i % 7 >= 5 ? 2 : 0));
                if (units == 0) continue;
                opening += units;
                insert(
                        id,
                        "SALE",
                        units,
                        start.plusDays(i).atTime(10 + random.nextInt(9), random.nextInt(60)));
            }
            insert(id, "OPENING", opening, start.atStartOfDay());
        }
    }

    private void insert(long id, String kind, int quantity, LocalDateTime date) {
        db.sql("insert into movements(product_id,kind,quantity,occurred_at) values(?,?,?,?)")
                .params(id, kind, quantity, date.atOffset(ZoneOffset.UTC))
                .update();
    }
}
