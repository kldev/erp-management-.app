create or replace procedure app.customer_change_details(
    p_id uuid, inout p_version bigint, p_kind text, p_name text, p_tax_country text, p_tax_number text)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    update app.customers
       set kind = p_kind,
           name = p_name,
           tax_country = p_tax_country,
           tax_number = p_tax_number,
           version = version + 1
     where id = p_id and version = p_version
    returning version into p_version;

    if not found then
        raise exception 'Customer % has changed', p_id using errcode = 'ER002';
    end if;
end
$$;

grant execute on procedure app.customer_change_details to erp_app;
