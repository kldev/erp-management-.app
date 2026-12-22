-- The rate from the day of the order, with which its prices were converted.
alter table app.orders
    add column exchange_rate       numeric(10, 4) check (exchange_rate > 0),
    add column exchange_rate_table text,
    add column exchange_rate_date  date,
    add constraint ck_order_exchange_rate check (
        case currency
            when 'PLN' then num_nonnulls(exchange_rate, exchange_rate_table, exchange_rate_date) = 0
            when 'EUR' then num_nulls(exchange_rate, exchange_rate_table, exchange_rate_date) = 0
            else false
        end);

-- With other parameters it would be a second procedure next to the old one.
drop procedure if exists app.order_create(
    uuid, uuid, uuid, boolean, text, text, text, text, text, numeric, jsonb, text);
