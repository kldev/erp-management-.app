create or replace function app.refuse_order_change() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    raise exception 'The content of an order never changes, cancel it and add another one';
end
$$;

-- Privileges are not enough: procedures run with the rights of the owner.
create or replace trigger order_lines_guard
    before update or delete on app.order_lines
    for each row execute function app.refuse_order_change();

create or replace trigger orders_guard
    before delete or update of id, number, request_key, customer_id, pickup, street, postal_code, city, country,
        currency, exchange_rate, exchange_rate_table, exchange_rate_date, net_total, created_at, created_by
    on app.orders
    for each row execute function app.refuse_order_change();
