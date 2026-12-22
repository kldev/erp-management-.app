create or replace view app.purchase_order_list as
select purchase.id,
       purchase.number,
       purchase.request_key,
       purchase.request_digest,
       purchase.supplier_id,
       supplier.name as supplier_name,
       purchase.status,
       purchase.author_id,
       author.name as author_name,
       -- Hibernate does not accept char(3) as a text.
       purchase.currency::text as currency,
       purchase.net_total,
       purchase.submitted_at,
       purchase.approved_by,
       approver.name as approved_by_name,
       purchase.approved_at,
       purchase.received_by,
       receiver.name as received_by_name,
       purchase.received_at,
       purchase.cancelled_at,
       purchase.version,
       purchase.created_at,
       purchase.created_by,
       -- A view in use accepts new columns only at the end.
       purchase.exchange_rate,
       purchase.exchange_rate_table,
       purchase.exchange_rate_date
from app.purchase_orders purchase
join app.suppliers supplier on supplier.id = purchase.supplier_id
join app.account_name author on author.id = purchase.author_id
left join app.account_name approver on approver.id = purchase.approved_by
left join app.account_name receiver on receiver.id = purchase.received_by;

grant select on app.purchase_order_list to erp_reader;
