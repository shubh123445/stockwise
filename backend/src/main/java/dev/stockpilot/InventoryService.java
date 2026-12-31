package dev.stockpilot;

import jakarta.validation.constraints.*;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.List;
import java.util.Locale;

@Service
class InventoryService {
    private final JdbcClient db;
    private final Clock clock;

    InventoryService(JdbcClient db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    record NewProduct(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,32}") String sku,
            @NotBlank @Size(max = 90) String name,
            @NotBlank @Size(max = 45) String category,
            @NotNull @Min(0) @Max(1000000) Integer openingStock,
            @NotNull @Min(0) @Max(1000000) Integer safetyStock) {}

    record Edit(
            @NotBlank @Size(max = 90) String name,
            @NotBlank @Size(max = 45) String category,
            @NotNull @Min(0) @Max(1000000) Integer safetyStock) {}

    enum Kind {
        SALE,
        RECEIPT
    }

    record Change(@NotNull Kind kind, @NotNull @Min(1) @Max(1000000) Integer quantity) {}

    record Product(
            long id,
            String sku,
            String name,
            String category,
            int stock,
            int safetyStock,
            Forecast forecast) {}

    record Movement(
            long id, String sku, String name, String kind, int quantity, Instant occurredAt) {}

    record Day(LocalDate date, long units) {}

    record Dashboard(
            LocalDate today,
            int horizon,
            List<Product> products,
            List<Day> history,
            List<Movement> movements) {}

    @Transactional
    public long create(NewProduct p) {
        long id =
                db.sql(
                                """
insert into products(sku,name,category,stock,safety_stock,tracked_from)
values (?,?,?,?,?,?) returning id
""")
                        .params(
                                p.sku().toUpperCase(Locale.ROOT),
                                p.name().strip(),
                                p.category().strip(),
                                p.openingStock(),
                                p.safetyStock(),
                                LocalDate.now(clock))
                        .query(Long.class)
                        .single();
        if (p.openingStock() > 0) log(id, "OPENING", p.openingStock());
        return id;
    }

    public void update(long id, Edit p) {
        int rows =
                db.sql(
                                "update products set name=?,category=?,safety_stock=? where id=?"
                                    + " and not archived")
                        .params(p.name().strip(), p.category().strip(), p.safetyStock(), id)
                        .update();
        if (rows == 0) throw missing();
    }

    @Transactional
    public void archive(long id) {
        if (lockStock(id) != 0) throw conflict("Only empty products can be archived");
        db.sql("update products set archived=true where id=?").param(id).update();
    }

    @Transactional
    public void move(long id, Change change) {
        int current = lockStock(id);
        long next =
                (long) current
                        + (change.kind() == Kind.SALE ? -change.quantity() : change.quantity());
        if (next < 0) throw conflict("Insufficient stock. Only " + current + " units available");
        if (next > Integer.MAX_VALUE) throw conflict("Stock limit exceeded");
        db.sql("update products set stock=? where id=?").params((int) next, id).update();
        log(id, change.kind().name(), change.quantity());
    }

    private int lockStock(long id) {
        return db.sql("select stock from products where id=? and not archived for update")
                .param(id)
                .query(Integer.class)
                .optional()
                .orElseThrow(InventoryService::missing);
    }

    private void log(long id, String kind, int quantity) {
        db.sql("insert into movements(product_id,kind,quantity) values(?,?,?)")
                .params(id, kind, quantity)
                .update();
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found");
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private List<Product> products(LocalDate today, int horizon, long productId) {
        if (horizon != 7 && horizon != 30)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose 7 or 30 days");
        return db.sql(
                        """
                        select p.*, least(28, greatest(0, cast(? as date)-p.tracked_from)) as days,
                               coalesce(sum(m.quantity),0) as sold
                        from products p left join movements m on p.id=m.product_id and m.kind='SALE'
                            and m.occurred_at >= ? and m.occurred_at < ?
                        where not p.archived and (? = 0 or p.id = ?)
                        group by p.id order by p.id
                        """)
                .params(
                        today,
                        today.minusDays(28).atStartOfDay().atOffset(ZoneOffset.UTC),
                        today.atStartOfDay().atOffset(ZoneOffset.UTC),
                        productId,
                        productId)
                .query(
                        (rs, n) -> {
                            int stock = rs.getInt("stock"), safety = rs.getInt("safety_stock");
                            var f =
                                    Forecast.calculate(
                                            rs.getInt("days"),
                                            rs.getLong("sold"),
                                            stock,
                                            safety,
                                            horizon);
                            return new Product(
                                    rs.getLong("id"),
                                    rs.getString("sku"),
                                    rs.getString("name"),
                                    rs.getString("category"),
                                    stock,
                                    safety,
                                    f);
                        })
                .list();
    }

    Product find(long id, int horizon) {
        if (id < 1) throw missing();
        return products(LocalDate.now(clock), horizon, id).stream()
                .findFirst()
                .orElseThrow(InventoryService::missing);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Dashboard dashboard(int horizon) {
        LocalDate today = LocalDate.now(clock);
        var history =
                db.sql(
                                """
with days as (select cast(? as date) - i as day from generate_series(1,28) as i),
units as (
    select (occurred_at at time zone 'UTC')::date as day, sum(quantity) as qty
    from movements m join products p on p.id=m.product_id
    where kind='SALE' and not p.archived and occurred_at >= ? group by 1
)
select day as date, coalesce(qty,0) as units from days left join units using(day) order by day
""")
                        .params(today, today.minusDays(28).atStartOfDay().atOffset(ZoneOffset.UTC))
                        .query(Day.class)
                        .list();
        var recent =
                db.sql(
                                """
                                select m.id,p.sku,p.name,m.kind,m.quantity,m.occurred_at
                                from movements m join products p on p.id=m.product_id
                                order by m.occurred_at desc, m.id desc limit 100
                                """)
                        .query(
                                (r, n) ->
                                        new Movement(
                                                r.getLong(1),
                                                r.getString(2),
                                                r.getString(3),
                                                r.getString(4),
                                                r.getInt(5),
                                                r.getTimestamp(6).toInstant()))
                        .list();
        return new Dashboard(today, horizon, products(today, horizon, 0), history, recent);
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "UTC")
    @Transactional
    public void snapshot() {
        LocalDate today = LocalDate.now(clock);
        for (int horizon : List.of(7, 30)) {
            for (var p : products(today, horizon, 0)) {
                db.sql(
                                """
insert into daily_forecasts(product_id,forecast_date,horizon,predicted,reorder)
values(?,?,?,?,?) on conflict do nothing
""")
                        .params(
                                p.id(),
                                today,
                                horizon,
                                p.forecast().demand(),
                                p.forecast().reorder())
                        .update();
            }
        }
    }
}
