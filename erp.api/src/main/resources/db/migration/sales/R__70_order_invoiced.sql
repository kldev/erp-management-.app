-- Changes nothing but the version, so an invoice and a cancellation at the same time cannot both succeed.
create or replace procedure app.order_invoiced(p_id uuid, inout p_version bigint)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    update app.orders
       set version = version + 1
     where id = p_id and version = p_version
    returning version into p_version;

    if not found then
        raise exception 'Order % has changed', p_id using errcode = 'ER002';
    end if;
end
$$;

grant execute on procedure app.order_invoiced to erp_app;
