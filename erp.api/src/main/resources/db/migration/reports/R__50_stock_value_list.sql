-- Products that lie in the warehouse, also inactive ones. The cost is the one from the catalog now, not from the purchase.
create or replace view app.stock_value_list as
select product.id as product_id,
       product.category_id,
       -- Polish order, whatever the language of the database: Ł comes after L.
       category.name collate "pl-x-icu" as category_name,
       stock.quantity,
       stock.quantity * product.cost as value
from app.stock_items stock
join app.products product on product.id = stock.product_id
join app.categories category on category.id = product.category_id
where stock.quantity > 0;

grant select on app.stock_value_list to erp_reader;
