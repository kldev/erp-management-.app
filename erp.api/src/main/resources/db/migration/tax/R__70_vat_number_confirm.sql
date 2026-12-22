create or replace procedure app.vat_number_confirm(
    p_country text, p_number text, p_checked_on date, p_note text)
    language plpgsql
    security definer
    set search_path = ''
as $$
begin
    -- VIES may answer at the same moment, and then its result stays. The caller reads which one it is.
    insert into app.vat_number_checks (country, number, checked_on, valid, source, confirmed_by, note)
    values (p_country, p_number, p_checked_on, true, 'manual', app.current_actor(), p_note)
    on conflict (country, number, checked_on) do nothing;
end
$$;

grant execute on procedure app.vat_number_confirm to erp_app;
