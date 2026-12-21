-- No version: concurrent changes wait for the lock on the row instead of being refused.
create table app.stock_items (
    product_id uuid primary key references app.products,
    quantity   integer not null check (quantity >= 0)
);

-- The checks only guard against a bug in the application, which refuses wrong data earlier.
create table app.stock_movements (
    id              uuid primary key,
    -- Taken after the lock on the stock, so it is the real order of the changes. A time is not.
    position        bigint      not null generated always as identity,
    product_id      uuid        not null references app.products,
    type            text        not null,
    change          integer     not null,
    quantity_after  integer     not null check (quantity_after >= 0),
    reason          text,
    document_type   text check (document_type in ('order', 'purchase_order')),
    document_id     uuid,
    document_number text,
    -- Not now(): that is the start of the transaction, which may have waited for the lock.
    created_at      timestamptz not null default clock_timestamp(),
    created_by      uuid        not null references app.accounts,
    constraint ck_stock_movement_change check (
        case type
            when 'receipt' then change > 0
            when 'return' then change > 0
            when 'issue' then change < 0
            when 'adjustment' then change <> 0
            else false
        end),
    constraint ck_stock_movement_cause check (
        case type
            when 'adjustment' then reason is not null and num_nonnulls(document_type, document_id, document_number) = 0
            else reason is null and num_nulls(document_type, document_id, document_number) = 0
        end)
);
create index ix_stock_movement_product on app.stock_movements (product_id, position);
-- Goods of one document cannot leave or come back twice.
create unique index ux_stock_movement_document on app.stock_movements (document_id, product_id, type);
