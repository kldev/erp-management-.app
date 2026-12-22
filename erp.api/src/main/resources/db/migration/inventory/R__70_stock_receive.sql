create or replace procedure app.stock_receive(
    p_document_type text, p_document_id uuid, p_document_number text,
    p_movement_ids uuid[], p_product_ids uuid[], p_quantities integer[])
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    with changed as (
        -- A product may come for the first time, and then it has no row to lock. The order is the same as
        -- when goods are issued, so two documents cannot block each other.
        insert into app.stock_items as item (product_id, quantity)
        select line.product_id, line.quantity
          from unnest(p_product_ids, p_quantities) line (product_id, quantity)
         order by line.product_id
        on conflict (product_id) do update set quantity = item.quantity + excluded.quantity
        returning item.product_id, item.quantity as quantity_after
    )
    insert into app.stock_movements (id, product_id, type, change, quantity_after,
                                     document_type, document_id, document_number, created_by)
    select line.movement_id, line.product_id, 'receipt', line.quantity, changed.quantity_after,
           p_document_type, p_document_id, p_document_number, app.current_actor()
      from changed
      join unnest(p_movement_ids, p_product_ids, p_quantities) line (movement_id, product_id, quantity)
        on line.product_id = changed.product_id;
end
$$;

grant execute on procedure app.stock_receive to erp_app;
