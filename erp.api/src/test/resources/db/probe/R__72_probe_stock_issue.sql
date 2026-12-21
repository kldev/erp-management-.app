create or replace procedure app.probe_stock_issue(p_products text[], p_quantities integer[])
    language plpgsql
    security definer
    set search_path = ''
as $$
begin
    -- Always in the same order, so two issues of the same products cannot block each other.
    perform from app.probe_stock
      where product = any (p_products)
      order by product
        for update;

    if exists (
        select
        from (select product, sum(quantity) as quantity
              from unnest(p_products, p_quantities) line (product, quantity)
              group by product) wanted
        left join app.probe_stock stock using (product)
        where coalesce(stock.quantity, 0) < wanted.quantity
    ) then
        raise exception 'Not enough stock' using errcode = 'ER903';
    end if;

    update app.probe_stock stock
       set quantity = stock.quantity - wanted.quantity
      from (select product, sum(quantity) as quantity
            from unnest(p_products, p_quantities) line (product, quantity)
            group by product) wanted
     where stock.product = wanted.product;
end
$$;

grant execute on procedure app.probe_stock_issue to erp_app;
