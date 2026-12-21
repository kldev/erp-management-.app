create or replace view app.order_line_list as
select line.order_id,
       line.position,
       line.product_id,
       line.sku,
       line.product_name,
       line.vat_category,
       line.quantity,
       line.unit_price,
       line.discount,
       line.net
from app.order_lines line;

grant select on app.order_line_list to erp_reader;
