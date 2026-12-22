-- What was sold: lines of sent and paid invoices, by the day of issue. Always in PLN.
create or replace view app.sales_line_list as
select line.invoice_id,
       line.position,
       invoice.issue_date,
       invoice.customer_id,
       -- Polish order, whatever the language of the database: Ł comes after L.
       customer.name collate "pl-x-icu" as customer_name,
       -- As on the invoice. Empty for a service.
       sold.sku,
       sold.name collate "pl-x-icu" as name,
       sold.quantity,
       line.net,
       line.vat
from app.invoice_line_in_pln line
join app.invoice_lines sold on sold.invoice_id = line.invoice_id and sold.position = line.position
join app.invoices invoice on invoice.id = line.invoice_id
join app.customers customer on customer.id = invoice.customer_id;

grant select on app.sales_line_list to erp_reader;
