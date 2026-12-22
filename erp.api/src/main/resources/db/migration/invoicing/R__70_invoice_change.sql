create or replace procedure app.invoice_change(
    p_id uuid, p_customer_id uuid, p_due_date date, p_currency text,
    p_net_total numeric, p_vat_total numeric, p_gross_total numeric, p_lines jsonb,
    inout p_version bigint)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    update app.invoices
       set customer_id = p_customer_id,
           due_date = p_due_date,
           currency = p_currency,
           net_total = p_net_total,
           vat_total = p_vat_total,
           gross_total = p_gross_total,
           version = version + 1
     where id = p_id and version = p_version
    returning version into p_version;

    if not found then
        raise exception 'Invoice % has changed', p_id using errcode = 'ER002';
    end if;

    perform app.replace_invoice_lines(p_id, p_lines);
end
$$;

grant execute on procedure app.invoice_change to erp_app;
