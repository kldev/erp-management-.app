-- The lines have no history: those of a sent invoice never change, and a draft shows its new totals.
create or replace function audit.log_invoice() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    perform audit.add_change('invoices', coalesce(new.id, old.id), tg_op,
        jsonb_build_object('number', old.number,
                           'order_id', old.order_id,
                           'customer_id', old.customer_id,
                           'status', old.status,
                           'buyer_kind', old.buyer_kind,
                           'buyer_name', old.buyer_name,
                           'buyer_tax_country', old.buyer_tax_country,
                           'buyer_tax_number', old.buyer_tax_number,
                           'buyer_street', old.buyer_street,
                           'buyer_postal_code', old.buyer_postal_code,
                           'buyer_city', old.buyer_city,
                           'buyer_country', old.buyer_country,
                           'delivery_country', old.delivery_country,
                           'currency', old.currency,
                           'exchange_rate', old.exchange_rate,
                           'exchange_rate_table', old.exchange_rate_table,
                           'exchange_rate_date', old.exchange_rate_date,
                           'issue_date', old.issue_date,
                           'due_date', old.due_date,
                           'net_total', old.net_total,
                           'vat_total', old.vat_total,
                           'gross_total', old.gross_total,
                           'paid_at', old.paid_at,
                           'cancelled_at', old.cancelled_at),
        jsonb_build_object('number', new.number,
                           'order_id', new.order_id,
                           'customer_id', new.customer_id,
                           'status', new.status,
                           'buyer_kind', new.buyer_kind,
                           'buyer_name', new.buyer_name,
                           'buyer_tax_country', new.buyer_tax_country,
                           'buyer_tax_number', new.buyer_tax_number,
                           'buyer_street', new.buyer_street,
                           'buyer_postal_code', new.buyer_postal_code,
                           'buyer_city', new.buyer_city,
                           'buyer_country', new.buyer_country,
                           'delivery_country', new.delivery_country,
                           'currency', new.currency,
                           'exchange_rate', new.exchange_rate,
                           'exchange_rate_table', new.exchange_rate_table,
                           'exchange_rate_date', new.exchange_rate_date,
                           'issue_date', new.issue_date,
                           'due_date', new.due_date,
                           'net_total', new.net_total,
                           'vat_total', new.vat_total,
                           'gross_total', new.gross_total,
                           'paid_at', new.paid_at,
                           'cancelled_at', new.cancelled_at));
    return null;
end
$$;

create or replace trigger invoices_audit
    after insert or update or delete on app.invoices
    for each row execute function audit.log_invoice();
