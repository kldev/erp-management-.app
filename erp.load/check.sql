-- Is the data still right after many people have worked at once? Fails, when it is not.
\set ON_ERROR_STOP on
\pset footer off

create temporary table checked as
select 'stock differs from its movements' as problem, count(*) as times
from app.stock_items item
full join (select product_id, sum(change) as total from app.stock_movements group by product_id) moved
    using (product_id)
where coalesce(item.quantity, 0) <> coalesce(moved.total, 0)
union all
select 'stock below zero', count(*) from app.stock_items where quantity < 0
union all
select 'low stock list is wrong', count(*)
from (select product.id
      from app.products product
      left join app.stock_items item on item.product_id = product.id
      where product.low_stock_threshold > 0
        and coalesce(item.quantity, 0) <= product.low_stock_threshold) low
full join app.low_stock_products listed on listed.product_id = low.id
where low.id is null or listed.product_id is null
union all
select 'number used twice', count(*)
from (select number from app.orders where number is not null group by number having count(*) > 1
      union all
      select number from app.invoices where number is not null group by number having count(*) > 1
      union all
      select number from app.purchase_orders where number is not null group by number having count(*) > 1) twice
union all
select 'order with two active invoices', count(*)
from (select order_id from app.invoices
      where order_id is not null and status <> 'cancelled'
      group by order_id having count(*) > 1) invoiced;

select problem, times from checked;

do $$
begin
    if exists (select from checked where times > 0) then
        raise exception 'The data is not right';
    end if;
end
$$;
