create or replace procedure app.purchase_order_submit(
    p_id uuid, p_exchange_rate numeric, p_exchange_rate_table text, p_exchange_rate_date date,
    inout p_version bigint)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    update app.purchase_orders
       set status = 'submitted',
           submitted_at = now(),
           exchange_rate = p_exchange_rate,
           exchange_rate_table = p_exchange_rate_table,
           exchange_rate_date = p_exchange_rate_date,
           version = version + 1
     where id = p_id and version = p_version
    returning version into p_version;

    if not found then
        raise exception 'Purchase % has changed', p_id using errcode = 'ER002';
    end if;
end
$$;

grant execute on procedure app.purchase_order_submit to erp_app;
