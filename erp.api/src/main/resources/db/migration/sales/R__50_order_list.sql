create or replace view app.order_list as
select orders.id,
       orders.number,
       orders.request_key,
       orders.customer_id,
       customer.name as customer_name,
       orders.status,
       orders.pickup,
       orders.street,
       orders.postal_code,
       orders.city,
       -- Hibernate does not accept char(2) and char(3) as a text.
       orders.country::text as country,
       orders.currency::text as currency,
       orders.net_total,
       orders.shipped_at,
       orders.delivered_at,
       orders.cancelled_at,
       orders.version,
       orders.created_at,
       orders.created_by,
       author.name as created_by_name,
       invoice.invoice_id,
       invoice.number as invoice_number,
       invoice.status as invoice_status,
       -- A view in use accepts new columns only at the end.
       orders.exchange_rate,
       orders.exchange_rate_table,
       orders.exchange_rate_date
from app.orders orders
join app.customers customer on customer.id = orders.customer_id
join app.account_name author on author.id = orders.created_by
left join app.order_invoice invoice on invoice.order_id = orders.id;

grant select on app.order_list to erp_reader;
