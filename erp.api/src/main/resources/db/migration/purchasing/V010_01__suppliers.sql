-- The checks only guard against a bug in the application, which refuses wrong data earlier.
create table app.suppliers (
    id          uuid primary key,
    name        text        not null,
    tax_country char(2)     not null,
    tax_number  text        not null,
    -- Empty when not given.
    email       text        not null,
    phone       text        not null,
    street      text        not null,
    postal_code text        not null,
    city        text        not null,
    country     char(2)     not null,
    active      boolean     not null default true,
    version     bigint      not null default 1,
    created_at  timestamptz not null default now(),
    created_by  uuid        not null references app.accounts
);
-- The application knows this name and turns a violation into a refusal.
create unique index ux_supplier_tax_number on app.suppliers (tax_country, tax_number);
