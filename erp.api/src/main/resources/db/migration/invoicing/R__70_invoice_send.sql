create or replace procedure app.invoice_send(
    p_id uuid, p_issue_date date,
    p_buyer_kind text, p_buyer_name text, p_buyer_tax_country text, p_buyer_tax_number text,
    p_buyer_street text, p_buyer_postal_code text, p_buyer_city text, p_buyer_country text,
    p_exchange_rate numeric, p_exchange_rate_table text, p_exchange_rate_date date,
    p_net_total numeric, p_vat_total numeric, p_gross_total numeric, p_lines jsonb,
    inout p_version bigint, inout p_number text)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    perform from app.invoices where id = p_id and version = p_version for update;

    if not found then
        raise exception 'Invoice % has changed', p_id using errcode = 'ER002';
    end if;

    -- While it is still a draft, because later the lines never change.
    perform app.replace_invoice_lines(p_id, p_lines);

    -- At the end, because other invoices wait for the counter. The year is the one of the issue
    -- date, not of the clock: they could differ for a moment on New Year's Eve.
    p_number := app.next_document_number(
        'INV', (p_issue_date + time '12:00') at time zone 'Europe/Warsaw');

    update app.invoices
       set status = 'sent',
           number = p_number,
           issue_date = p_issue_date,
           buyer_kind = p_buyer_kind,
           buyer_name = p_buyer_name,
           buyer_tax_country = p_buyer_tax_country,
           buyer_tax_number = p_buyer_tax_number,
           buyer_street = p_buyer_street,
           buyer_postal_code = p_buyer_postal_code,
           buyer_city = p_buyer_city,
           buyer_country = p_buyer_country,
           exchange_rate = p_exchange_rate,
           exchange_rate_table = p_exchange_rate_table,
           exchange_rate_date = p_exchange_rate_date,
           net_total = p_net_total,
           vat_total = p_vat_total,
           gross_total = p_gross_total,
           version = version + 1
     where id = p_id
    returning version into p_version;
end
$$;

grant execute on procedure app.invoice_send to erp_app;
