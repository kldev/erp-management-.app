-- Only procedures may call it, and only for a draft. The lines stay in the order in which they came.
create or replace function app.replace_purchase_order_lines(p_purchase_order_id uuid, p_lines jsonb) returns void
    language plpgsql
    set search_path = ''
as $$
begin
    delete from app.purchase_order_lines where purchase_order_id = p_purchase_order_id;

    insert into app.purchase_order_lines (
        purchase_order_id, position, product_id, sku, product_name, vat_category, quantity, unit_cost, net)
    select p_purchase_order_id, line.position, line.product_id, line.sku, line.product_name,
           line.vat_category, line.quantity, line.unit_cost, line.net
    from rows from (jsonb_to_recordset(p_lines) as (
             product_id uuid, sku text, product_name text, vat_category text,
             quantity integer, unit_cost numeric, net numeric))
         with ordinality as line (product_id, sku, product_name, vat_category,
                                  quantity, unit_cost, net, position);
end
$$;
