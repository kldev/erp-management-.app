-- The checks only guard against a bug in the application, which refuses wrong data earlier.
create table app.purchase_orders (
    id             uuid primary key,
    number         text           not null unique,
    -- Given by the application before the purchase, so a repeated request finds the first one.
    request_key    uuid           not null,
    -- SHA-256 of the first request. A draft may change, so its content cannot tell what was asked for.
    request_digest text           not null check (request_digest ~ '^[0-9a-f]{64}$'),
    supplier_id    uuid           not null references app.suppliers,
    status         text           not null default 'draft',
    -- Who changed the content last, not always the one who created it.
    author_id      uuid           not null references app.accounts,
    currency       char(3)        not null,
    net_total      numeric(18, 2) not null check (net_total >= 0),
    submitted_at   timestamptz,
    approved_by    uuid references app.accounts,
    approved_at    timestamptz,
    received_by    uuid references app.accounts,
    received_at    timestamptz,
    cancelled_at   timestamptz,
    version        bigint         not null default 1,
    created_at     timestamptz    not null default now(),
    created_by     uuid           not null references app.accounts,
    constraint ck_purchase_order_approval check ((approved_by is null) = (approved_at is null)),
    constraint ck_purchase_order_receipt check ((received_by is null) = (received_at is null)),
    -- Every status has the times of the moves that led to it, and no others.
    constraint ck_purchase_order_status check (
        case status
            when 'draft' then num_nonnulls(submitted_at, approved_at, received_at, cancelled_at) = 0
            when 'submitted' then submitted_at is not null and num_nonnulls(approved_at, received_at, cancelled_at) = 0
            when 'approved' then num_nulls(submitted_at, approved_at) = 0 and num_nonnulls(received_at, cancelled_at) = 0
            when 'received' then num_nulls(submitted_at, approved_at, received_at) = 0 and cancelled_at is null
            -- From any status before the receipt.
            when 'cancelled' then cancelled_at is not null and received_at is null
                and (approved_at is null or submitted_at is not null)
            else false
        end)
);
-- The application knows this name. A key counts only for its author, so nobody gets a purchase of somebody else.
create unique index ux_purchase_order_request_key on app.purchase_orders (created_by, request_key);
create index ix_purchase_order_created on app.purchase_orders (created_at desc, id desc);
create index ix_purchase_order_supplier on app.purchase_orders (supplier_id, created_at desc, id desc);

create table app.purchase_order_lines (
    purchase_order_id uuid           not null references app.purchase_orders,
    position          integer        not null check (position > 0),
    product_id        uuid           not null references app.products,
    -- A copy from the last change of the draft, so a change in the catalog does not touch it.
    sku               text           not null,
    product_name      text           not null,
    vat_category      text           not null check (vat_category in ('standard', 'reduced', 'super_reduced', 'zero')),
    quantity          integer        not null check (quantity > 0),
    unit_cost         numeric(18, 2) not null check (unit_cost >= 0),
    net               numeric(18, 2) not null,
    primary key (purchase_order_id, position),
    constraint ux_purchase_order_line_product unique (purchase_order_id, product_id),
    constraint ck_purchase_order_line_net check (net = quantity * unit_cost)
);
