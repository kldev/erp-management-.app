create or replace procedure app.invoice_create(
    p_id uuid, p_order_id uuid, p_customer_id uuid, p_delivery_country text, p_due_date date,
    p_currency text, p_net_total numeric, p_vat_total numeric, p_gross_total numeric, p_lines jsonb)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    -- A second invoice for the same order waits here for the first one and then breaks the unique index.
    insert into app.invoices (
        id, order_id, customer_id, delivery_country, due_date,
        currency, net_total, vat_total, gross_total, created_by)
    values (
        p_id, p_order_id, p_customer_id, p_delivery_country, p_due_date,
        p_currency, p_net_total, p_vat_total, p_gross_total, app.current_actor());

    perform app.replace_invoice_lines(p_id, p_lines);
end
$$;

grant execute on procedure app.invoice_create to erp_app;
