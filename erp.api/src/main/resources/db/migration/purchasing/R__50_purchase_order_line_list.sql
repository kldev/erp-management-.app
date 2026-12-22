create or replace view app.purchase_order_line_list as
select line.purchase_order_id,
       line.position,
       line.product_id,
       line.sku,
       line.product_name,
       line.vat_category,
       line.quantity,
       line.unit_cost,
       line.net,
       -- The current one: a draft with an inactive product cannot be submitted.
       product.active as product_active
from app.purchase_order_lines line
join app.products product on product.id = line.product_id;

grant select on app.purchase_order_line_list to erp_reader;
