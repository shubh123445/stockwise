create table products (
    id bigint generated always as identity primary key,
    sku varchar(32) unique not null,
    name varchar(90) not null,
    category varchar(45) not null,
    stock integer not null check(stock >= 0),
    safety_stock integer not null check(safety_stock >= 0),
    tracked_from date not null,
    archived boolean default false not null
);

create table movements (
    id bigint generated always as identity primary key,
    product_id bigint not null references products(id),
    kind varchar(10) not null check(kind in ('SALE','RECEIPT','OPENING')),
    quantity integer not null check(quantity > 0),
    occurred_at timestamptz not null default now()
);
create index movements_product_time on movements(product_id, occurred_at);
create index movements_recent on movements(occurred_at desc);

create table daily_forecasts (
    product_id bigint references products(id),
    forecast_date date not null,
    horizon integer not null,
    predicted bigint not null,
    reorder bigint not null,
    primary key (product_id, forecast_date, horizon)
);
