-- The rate from the day of the submission. It decides whether the author may approve the purchase.
alter table app.purchase_orders
    add column exchange_rate       numeric(10, 4) check (exchange_rate > 0),
    add column exchange_rate_table text,
    add column exchange_rate_date  date,
    -- A draft has none, and so has a purchase cancelled before it was submitted.
    add constraint ck_purchase_order_exchange_rate check (
        num_nonnulls(exchange_rate, exchange_rate_table, exchange_rate_date)
            = case when currency = 'EUR' and submitted_at is not null then 3 else 0 end),
    add constraint ck_purchase_order_currency check (currency in ('PLN', 'EUR'));

-- With other parameters they would be second procedures next to the old ones.
drop procedure if exists app.purchase_order_change(uuid, uuid, numeric, jsonb, bigint);
drop procedure if exists app.purchase_order_submit(uuid, bigint);
