-- Puts products on the list of low stock or takes them off it, after their quantity or threshold has changed.
create or replace function app.low_stock_refresh(p_product_ids uuid[]) returns void
    language plpgsql
    set search_path = ''
as $$
begin
    -- A change of the threshold holds this row too, so the later of the two sees what the earlier one did.
    -- The same order in every transaction, so two documents cannot block each other.
    perform from app.products
      where id = any (p_product_ids)
      order by id
        for share;

    with product as (
        select product.id,
               -- A threshold of zero turns the warning off.
               product.low_stock_threshold > 0
                   and coalesce(item.quantity, 0) <= product.low_stock_threshold as low
          from app.products product
          left join app.stock_items item on item.product_id = product.id
         where product.id = any (p_product_ids)
    ), no_longer_low as (
        delete from app.low_stock_products listed
         using product
         where listed.product_id = product.id and not product.low
    )
    insert into app.low_stock_products (product_id)
    select id from product where low
    on conflict (product_id) do nothing;
end
$$;
