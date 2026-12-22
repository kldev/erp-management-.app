-- One row says which rate counts for documents of one day. A table of rates alone would not tell whether
-- a later one was never published or only not fetched yet.
create table app.exchange_rates (
    currency     char(3)        not null check (currency = 'EUR'),
    document_day date           not null,
    rate         numeric(10, 4) not null check (rate > 0),
    table_number text           not null check (table_number <> ''),
    published_on date           not null,
    saved_at     timestamptz    not null default now(),
    primary key (currency, document_day),
    constraint ck_exchange_rate_published_before check (published_on < document_day)
);
