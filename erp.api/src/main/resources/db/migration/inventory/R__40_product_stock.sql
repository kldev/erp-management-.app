-- Has a row for every product, also for one without any movement yet.
create or replace view app.product_stock as
select product.id as product_id,
       coalesce(item.quantity, 0) as quantity,
       -- A threshold of zero turns the warning off.
       product.low_stock_threshold > 0
           and coalesce(item.quantity, 0) <= product.low_stock_threshold as low
from app.products product
left join app.stock_items item on item.product_id = product.id;

grant select on app.product_stock to erp_reader;
