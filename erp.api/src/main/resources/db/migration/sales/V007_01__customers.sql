-- The checks only guard against a bug in the application, which refuses wrong data earlier.
create table app.customers (
    id          uuid primary key,
    kind        text        not null check (kind in ('company', 'person')),
    name        text        not null,
    tax_country char(2),
    tax_number  text,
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
    created_by  uuid        not null references app.accounts,
    -- A company has the whole tax number, a person has none.
    constraint ck_customer_tax_number check (
        (tax_country is not null) = (kind = 'company') and (tax_number is not null) = (kind = 'company'))
);
-- The application knows this name and turns a violation into a refusal. Persons have no number,
-- and empty values never equal each other.
create unique index ux_customer_tax_number on app.customers (tax_country, tax_number);
