-- Invoices that wait for the payment. There are no partial payments, so the whole amount is due.
create or replace view app.receivable_list as
select invoice.id as invoice_id,
       invoice.customer_id,
       -- Polish order, whatever the language of the database: Ł comes after L.
       customer.name collate "pl-x-icu" as customer_name,
       invoice.due_date,
       amount.gross
from app.invoices invoice
join app.customers customer on customer.id = invoice.customer_id
cross join lateral (
    select sum(line.net + line.vat) as gross
    from app.invoice_line_in_pln line
    where line.invoice_id = invoice.id) amount
where invoice.status = 'sent';

grant select on app.receivable_list to erp_reader;
