create table app.categories (
    id         uuid primary key,
    name       text        not null,
    active     boolean     not null default true,
    version    bigint      not null default 1,
    created_at timestamptz not null default now(),
    created_by uuid        not null references app.accounts
);
-- The application knows this name and turns a violation into a refusal.
create unique index ux_category_name on app.categories (lower(name));

-- The checks only guard against a bug in the application, which refuses wrong data earlier.
create table app.products (
    id                  uuid primary key,
    sku                 text           not null,
    name                text           not null,
    description         text           not null,
    category_id         uuid           not null references app.categories,
    price               numeric(18, 2) not null check (price >= 0),
    price_currency      char(3)        not null check (price_currency in ('PLN', 'EUR')),
    cost                numeric(18, 2) not null check (cost >= 0),
    cost_currency       char(3)        not null check (cost_currency in ('PLN', 'EUR')),
    vat_category        text           not null
        check (vat_category in ('standard', 'reduced', 'super_reduced', 'zero')),
    low_stock_threshold integer        not null check (low_stock_threshold >= 0),
    active              boolean        not null default true,
    version             bigint         not null default 1,
    created_at          timestamptz    not null default now(),
    created_by          uuid           not null references app.accounts
);
-- The application knows this name and turns a violation into a refusal.
create unique index ux_product_sku on app.products (lower(sku));
create index ix_product_category on app.products (category_id);
