create or replace view app.stock_movement_list as
select movement.id,
       movement.position,
       movement.product_id,
       movement.type,
       movement.change,
       movement.quantity_after,
       movement.reason,
       movement.created_at,
       author.name as created_by_name,
       movement.document_type,
       movement.document_id,
       movement.document_number
from app.stock_movements movement
join app.account_name author on author.id = movement.created_by;

grant select on app.stock_movement_list to erp_reader;
