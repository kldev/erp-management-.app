create or replace procedure app.stock_issue(
    p_document_type text, p_document_id uuid, p_document_number text,
    p_movement_ids uuid[], p_product_ids uuid[], p_quantities integer[])
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
declare
    issued integer;
    missing jsonb;
begin
    -- The same order in every transaction, so two documents cannot block each other.
    with locked as (
        select product_id, quantity from app.stock_items
         where product_id = any (p_product_ids)
         order by product_id
           for update
    )
    -- All shortages at once. A product never in stock has no row at all.
    select jsonb_agg(jsonb_build_object(
               'productId', line.product_id,
               'requested', line.quantity,
               'available', coalesce(item.quantity, 0)) order by line.product_id)
      into missing
      from unnest(p_product_ids, p_quantities) line (product_id, quantity)
      left join locked item on item.product_id = line.product_id
     where coalesce(item.quantity, 0) < line.quantity;

    if missing is not null then
        raise exception 'Not enough stock for document %', p_document_number
            using errcode = 'ER003', detail = missing::text;
    end if;

    with changed as (
        update app.stock_items item
           set quantity = item.quantity - line.quantity
          from unnest(p_movement_ids, p_product_ids, p_quantities) line (movement_id, product_id, quantity)
         where item.product_id = line.product_id
        returning line.movement_id, item.product_id, -line.quantity as change, item.quantity as quantity_after
    )
    insert into app.stock_movements (id, product_id, type, change, quantity_after,
                                     document_type, document_id, document_number, created_by)
    select movement_id, product_id, 'issue', change, quantity_after,
           p_document_type, p_document_id, p_document_number, app.current_actor()
    from changed;

    -- The goods are there and locked, so a line left out is a bug, such as a repeated product.
    get diagnostics issued = row_count;
    if issued <> cardinality(p_product_ids) then
        raise exception 'Document % has lines that cannot be issued', p_document_number;
    end if;
end
$$;

grant execute on procedure app.stock_issue to erp_app;
