-- The lines have no history: after the draft they never change, and a changed draft shows its new total.
create or replace function audit.log_purchase_order() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    perform audit.add_change('purchase_orders', coalesce(new.id, old.id), tg_op,
        jsonb_build_object('number', old.number,
                           'supplier_id', old.supplier_id,
                           'status', old.status,
                           'author_id', old.author_id,
                           'currency', old.currency,
                           'exchange_rate', old.exchange_rate,
                           'exchange_rate_table', old.exchange_rate_table,
                           'exchange_rate_date', old.exchange_rate_date,
                           'net_total', old.net_total,
                           'submitted_at', old.submitted_at,
                           'approved_by', old.approved_by,
                           'approved_at', old.approved_at,
                           'received_by', old.received_by,
                           'received_at', old.received_at,
                           'cancelled_at', old.cancelled_at),
        jsonb_build_object('number', new.number,
                           'supplier_id', new.supplier_id,
                           'status', new.status,
                           'author_id', new.author_id,
                           'currency', new.currency,
                           'exchange_rate', new.exchange_rate,
                           'exchange_rate_table', new.exchange_rate_table,
                           'exchange_rate_date', new.exchange_rate_date,
                           'net_total', new.net_total,
                           'submitted_at', new.submitted_at,
                           'approved_by', new.approved_by,
                           'approved_at', new.approved_at,
                           'received_by', new.received_by,
                           'received_at', new.received_at,
                           'cancelled_at', new.cancelled_at));
    return null;
end
$$;

create or replace trigger purchase_orders_audit
    after insert or update or delete on app.purchase_orders
    for each row execute function audit.log_purchase_order();
