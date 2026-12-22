-- The lines have no history, because they never change.
create or replace function audit.log_order() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    perform audit.add_change('orders', coalesce(new.id, old.id), tg_op,
        jsonb_build_object('number', old.number,
                           'customer_id', old.customer_id,
                           'status', old.status,
                           'pickup', old.pickup,
                           'street', old.street,
                           'postal_code', old.postal_code,
                           'city', old.city,
                           'country', old.country,
                           'currency', old.currency,
                           'exchange_rate', old.exchange_rate,
                           'exchange_rate_table', old.exchange_rate_table,
                           'exchange_rate_date', old.exchange_rate_date,
                           'net_total', old.net_total,
                           'shipped_at', old.shipped_at,
                           'delivered_at', old.delivered_at,
                           'cancelled_at', old.cancelled_at),
        jsonb_build_object('number', new.number,
                           'customer_id', new.customer_id,
                           'status', new.status,
                           'pickup', new.pickup,
                           'street', new.street,
                           'postal_code', new.postal_code,
                           'city', new.city,
                           'country', new.country,
                           'currency', new.currency,
                           'exchange_rate', new.exchange_rate,
                           'exchange_rate_table', new.exchange_rate_table,
                           'exchange_rate_date', new.exchange_rate_date,
                           'net_total', new.net_total,
                           'shipped_at', new.shipped_at,
                           'delivered_at', new.delivered_at,
                           'cancelled_at', new.cancelled_at));
    return null;
end
$$;

create or replace trigger orders_audit
    after insert or update or delete on app.orders
    for each row execute function audit.log_order();
