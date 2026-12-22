-- Products low on stock, kept ready. The threshold and the quantity are in two tables, so no index can find
-- these products, and each look at them would go through the whole catalog.
create table app.low_stock_products (
    product_id uuid primary key references app.products
);

insert into app.low_stock_products (product_id)
select product.id
from app.products product
left join app.stock_items item on item.product_id = product.id
where product.low_stock_threshold > 0 and coalesce(item.quantity, 0) <= product.low_stock_threshold;
