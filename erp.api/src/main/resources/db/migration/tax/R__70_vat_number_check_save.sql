create or replace procedure app.vat_number_check_save(
    p_country text, p_number text, p_checked_on date, p_valid boolean)
    language plpgsql
    security definer
    set search_path = ''
as $$
begin
    -- The first result of the day stays, whoever gave it: an invoice may already depend on it.
    insert into app.vat_number_checks (country, number, checked_on, valid, source)
    values (p_country, p_number, p_checked_on, p_valid, 'vies')
    on conflict (country, number, checked_on) do nothing;
end
$$;

grant execute on procedure app.vat_number_check_save to erp_app;
