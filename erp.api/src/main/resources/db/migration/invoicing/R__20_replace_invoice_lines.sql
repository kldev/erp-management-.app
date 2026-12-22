-- Only procedures may call it, and only for a draft. The lines stay in the order in which they came.
create or replace function app.replace_invoice_lines(p_invoice_id uuid, p_lines jsonb) returns void
    language plpgsql
    set search_path = ''
as $$
begin
    delete from app.invoice_lines where invoice_id = p_invoice_id;

    insert into app.invoice_lines (
        invoice_id, position, sku, name, vat_category, quantity, unit_price, discount, net,
        vat_rate, vat_country, tax_basis, vat, gross, vat_pln)
    select p_invoice_id, line.position, line.sku, line.name, line.vat_category, line.quantity,
           line.unit_price, line.discount, line.net,
           line.vat_rate, line.vat_country, line.tax_basis, line.vat, line.gross, line.vat_pln
    from rows from (jsonb_to_recordset(p_lines) as (
             sku text, name text, vat_category text, quantity integer,
             unit_price numeric, discount numeric, net numeric,
             vat_rate numeric, vat_country text, tax_basis text, vat numeric, gross numeric,
             vat_pln numeric))
         with ordinality as line (sku, name, vat_category, quantity, unit_price, discount, net,
                                  vat_rate, vat_country, tax_basis, vat, gross, vat_pln, position);
end
$$;
