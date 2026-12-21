create or replace view app.product_list as
select product.id,
       product.sku,
       -- Polish order, whatever the language of the database: Ł comes after L.
       product.name collate "pl-x-icu" as name,
       product.description,
       product.category_id,
       category.name as category_name,
       category.active as category_active,
       product.price,
       -- Hibernate does not accept char(3) as a text.
       product.price_currency::text as price_currency,
       product.cost,
       product.cost_currency::text as cost_currency,
       product.vat_category,
       product.low_stock_threshold,
       product.active,
       product.version,
       -- A new column can only be the last one.
       stock.quantity as stock,
       stock.low as low_stock
from app.products product
join app.categories category on category.id = product.category_id
join app.product_stock stock on stock.product_id = product.id;

grant select on app.product_list to erp_reader;
