create or replace view app.invoice_line_list as
select line.invoice_id,
       line.position,
       line.sku,
       line.name,
       line.vat_category,
       line.quantity,
       line.unit_price,
       line.discount,
       line.net,
       line.vat_rate,
       -- Hibernate does not accept char(2) as a text.
       line.vat_country::text as vat_country,
       line.tax_basis,
       line.vat,
       line.gross,
       -- A view in use accepts new columns only at the end.
       line.vat_pln
from app.invoice_lines line;

grant select on app.invoice_line_list to erp_reader;
