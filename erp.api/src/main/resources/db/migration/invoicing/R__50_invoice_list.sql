create or replace view app.invoice_list as
select invoice.id,
       invoice.number,
       invoice.order_id,
       orders.number as order_number,
       invoice.customer_id,
       invoice.status,
       buyer.kind as buyer_kind,
       buyer.name as buyer_name,
       -- Hibernate does not accept char(2) and char(3) as a text.
       buyer.tax_country::text as buyer_tax_country,
       buyer.tax_number as buyer_tax_number,
       buyer.street as buyer_street,
       buyer.postal_code as buyer_postal_code,
       buyer.city as buyer_city,
       buyer.country::text as buyer_country,
       invoice.delivery_country::text as delivery_country,
       invoice.currency::text as currency,
       invoice.issue_date,
       invoice.due_date,
       -- On the due date itself there is still time to pay.
       invoice.status = 'sent' and invoice.due_date < (now() at time zone 'Europe/Warsaw')::date as overdue,
       invoice.net_total,
       invoice.vat_total,
       invoice.gross_total,
       invoice.paid_at,
       invoice.cancelled_at,
       invoice.version,
       invoice.created_at,
       invoice.created_by,
       author.name as created_by_name,
       -- A view in use accepts new columns only at the end.
       invoice.exchange_rate,
       invoice.exchange_rate_table,
       invoice.exchange_rate_date,
       invoice.status in ('sent', 'paid')
           and invoice.delivery_country <> 'PL'
           and exists (select from app.invoice_lines line
                        where line.invoice_id = invoice.id and line.tax_basis = 'intra_eu_supply')
           and not exists (select from app.export_evidence evidence
                            where evidence.invoice_id = invoice.id) as evidence_missing
from app.invoices invoice
join app.customers customer on customer.id = invoice.customer_id
join app.account_name author on author.id = invoice.created_by
left join app.orders orders on orders.id = invoice.order_id
-- Either the copy or the current customer, never a mix: a person has no tax number to copy.
cross join lateral (
    select invoice.buyer_kind, invoice.buyer_name, invoice.buyer_tax_country, invoice.buyer_tax_number,
           invoice.buyer_street, invoice.buyer_postal_code, invoice.buyer_city, invoice.buyer_country
     where invoice.number is not null
    union all
    select customer.kind, customer.name, customer.tax_country, customer.tax_number,
           customer.street, customer.postal_code, customer.city, customer.country
     where invoice.number is null
) as buyer (kind, name, tax_country, tax_number, street, postal_code, city, country);

grant select on app.invoice_list to erp_reader;
