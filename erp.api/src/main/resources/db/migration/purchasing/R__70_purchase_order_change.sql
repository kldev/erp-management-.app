create or replace procedure app.purchase_order_change(
    p_id uuid, p_supplier_id uuid, p_currency text, p_net_total numeric, p_lines jsonb,
    inout p_version bigint)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    update app.purchase_orders
       set supplier_id = p_supplier_id,
           currency = p_currency,
           net_total = p_net_total,
           -- Whoever changes the content may not approve a large amount alone.
           author_id = app.current_actor(),
           version = version + 1
     where id = p_id and version = p_version
    returning version into p_version;

    if not found then
        raise exception 'Purchase % has changed', p_id using errcode = 'ER002';
    end if;

    perform app.replace_purchase_order_lines(p_id, p_lines);
end
$$;

grant execute on procedure app.purchase_order_change to erp_app;
