-- The invoice that stops an order from being cancelled or invoiced again, also a draft.
-- At most one for an order, see ux_invoice_active_order.
create or replace view app.order_invoice as
select invoice.order_id,
       invoice.id as invoice_id,
       invoice.number,
       invoice.status
from app.invoices invoice
where invoice.order_id is not null and invoice.status <> 'cancelled';
