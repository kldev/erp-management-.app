create or replace procedure app.stock_adjust(p_id uuid, p_product_id uuid, p_change integer, p_reason text)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
declare
    total integer;
begin
    insert into app.stock_items (product_id, quantity)
    values (p_product_id, 0)
    on conflict (product_id) do nothing;

    -- Waits for the others and then sees the quantity they have left.
    update app.stock_items
       set quantity = quantity + p_change
     where product_id = p_product_id and quantity + p_change >= 0
    returning quantity into total;

    if not found then
        raise exception 'Not enough stock of product %', p_product_id using errcode = 'ER003';
    end if;

    insert into app.stock_movements (id, product_id, type, change, quantity_after, reason, created_by)
    values (p_id, p_product_id, 'adjustment', p_change, total, p_reason, app.current_actor());
end
$$;

grant execute on procedure app.stock_adjust to erp_app;
