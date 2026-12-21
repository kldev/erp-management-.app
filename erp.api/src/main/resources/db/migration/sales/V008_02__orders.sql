-- The checks only guard against a bug in the application, which refuses wrong data earlier.
create table app.orders (
    id           uuid primary key,
    number       text           not null unique,
    -- Given by the application before the order, so a repeated request finds the first one.
    request_key  uuid           not null,
    customer_id  uuid           not null references app.customers,
    status       text           not null default 'pending',
    -- The customer takes the goods from the warehouse, and the address is the one of the warehouse.
    pickup       boolean        not null,
    street       text           not null,
    postal_code  text           not null,
    city         text           not null,
    country      char(2)        not null,
    currency     char(3)        not null,
    net_total    numeric(18, 2) not null check (net_total >= 0),
    shipped_at   timestamptz,
    delivered_at timestamptz,
    cancelled_at timestamptz,
    version      bigint         not null default 1,
    created_at   timestamptz    not null default now(),
    created_by   uuid           not null references app.accounts,
    -- Every status has the times of the moves that led to it, and no others.
    constraint ck_order_status check (
        case status
            when 'pending' then num_nonnulls(shipped_at, delivered_at, cancelled_at) = 0
            when 'shipped' then shipped_at is not null and num_nonnulls(delivered_at, cancelled_at) = 0
            when 'delivered' then num_nulls(shipped_at, delivered_at) = 0 and cancelled_at is null
            when 'cancelled' then cancelled_at is not null and num_nonnulls(shipped_at, delivered_at) = 0
            else false
        end)
);
-- The application knows this name. A key counts only for its author, so nobody gets an order of somebody else.
create unique index ux_order_request_key on app.orders (created_by, request_key);
create index ix_order_created on app.orders (created_at desc, id desc);
create index ix_order_customer on app.orders (customer_id, created_at desc, id desc);

create table app.order_lines (
    order_id     uuid           not null references app.orders,
    position     integer        not null check (position > 0),
    product_id   uuid           not null references app.products,
    -- A copy from the moment of the order, so a change in the catalog does not touch it.
    sku          text           not null,
    product_name text           not null,
    vat_category text           not null check (vat_category in ('standard', 'reduced', 'super_reduced', 'zero')),
    quantity     integer        not null check (quantity > 0),
    unit_price   numeric(18, 2) not null check (unit_price >= 0),
    discount     numeric(5, 2)  not null check (discount between 0 and 100),
    net          numeric(18, 2) not null check (net >= 0),
    primary key (order_id, position),
    constraint ux_order_line_product unique (order_id, product_id)
);
