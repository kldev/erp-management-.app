create or replace procedure app.supplier_change_address(
    p_id uuid, inout p_version bigint, p_street text, p_postal_code text, p_city text, p_country text)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    update app.suppliers
       set street = p_street,
           postal_code = p_postal_code,
           city = p_city,
           country = p_country,
           version = version + 1
     where id = p_id and version = p_version
    returning version into p_version;

    if not found then
        raise exception 'Supplier % has changed', p_id using errcode = 'ER002';
    end if;
end
$$;

grant execute on procedure app.supplier_change_address to erp_app;
