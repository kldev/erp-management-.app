create or replace procedure app.stock_return(
    p_document_type text, p_document_id uuid, p_document_number text,
    p_movement_ids uuid[], p_product_ids uuid[], p_quantities integer[])
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
declare
    returned integer;
begin
    -- The same order as when goods are issued, so the two cannot block each other.
    perform from app.stock_items
      where product_id = any (p_product_ids)
      order by product_id
        for update;

    with changed as (
        update app.stock_items item
           set quantity = item.quantity + line.quantity
          from unnest(p_movement_ids, p_product_ids, p_quantities) line (movement_id, product_id, quantity)
         where item.product_id = line.product_id
        returning line.movement_id, item.product_id, line.quantity as change, item.quantity as quantity_after
    )
    insert into app.stock_movements (id, product_id, type, change, quantity_after,
                                     document_type, document_id, document_number, created_by)
    select movement_id, product_id, 'return', change, quantity_after,
           p_document_type, p_document_id, p_document_number, app.current_actor()
    from changed;

    -- Only issued goods come back, and those have a row. Without it this is a bug, not a refusal.
    get diagnostics returned = row_count;
    if returned <> cardinality(p_product_ids) then
        raise exception 'Document % returns goods that never left', p_document_number;
    end if;
end
$$;

grant execute on procedure app.stock_return to erp_app;
