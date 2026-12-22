create or replace procedure app.exchange_rate_save(
    p_currency text, p_document_day date, p_rate numeric, p_table_number text, p_published_on date)
    language plpgsql
    security definer
    set search_path = ''
as $$
begin
    -- The first one stays: documents may already have it. Two instances may also save at once.
    insert into app.exchange_rates (currency, document_day, rate, table_number, published_on)
    values (p_currency, p_document_day, p_rate, p_table_number, p_published_on)
    on conflict (currency, document_day) do nothing;
end
$$;

grant execute on procedure app.exchange_rate_save to erp_app;
