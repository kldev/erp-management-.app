-- Lines of invoices that count in reports, always in PLN. An invoice in EUR keeps its own rate, so a later one changes nothing.
create or replace view app.invoice_line_in_pln as
select line.invoice_id,
       line.position,
       case invoice.currency when 'PLN' then line.net else round(line.net * invoice.exchange_rate, 2) end as net,
       case invoice.currency when 'PLN' then line.vat else line.vat_pln end as vat
from app.invoice_lines line
join app.invoices invoice on invoice.id = line.invoice_id
where invoice.status in ('sent', 'paid');
