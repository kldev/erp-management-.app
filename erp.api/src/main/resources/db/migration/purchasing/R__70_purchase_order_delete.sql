create or replace procedure app.purchase_order_delete(p_id uuid, p_version bigint)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    perform from app.purchase_orders where id = p_id and version = p_version for update;

    if not found then
        raise exception 'Purchase % has changed', p_id using errcode = 'ER002';
    end if;

    delete from app.purchase_order_lines where purchase_order_id = p_id;
    delete from app.purchase_orders where id = p_id;
end
$$;

grant execute on procedure app.purchase_order_delete to erp_app;
