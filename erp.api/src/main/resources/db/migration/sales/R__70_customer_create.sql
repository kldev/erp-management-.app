create or replace procedure app.customer_create(
    p_id uuid, p_kind text, p_name text, p_tax_country text, p_tax_number text, p_email text, p_phone text,
    p_street text, p_postal_code text, p_city text, p_country text)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    insert into app.customers (
        id, kind, name, tax_country, tax_number, email, phone, street, postal_code, city, country, created_by)
    values (
        p_id, p_kind, p_name, p_tax_country, p_tax_number, p_email, p_phone, p_street, p_postal_code, p_city,
        p_country, app.current_actor());
end
$$;

grant execute on procedure app.customer_create to erp_app;
