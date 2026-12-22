create or replace procedure app.order_create(
    p_id uuid, p_request_key uuid, p_customer_id uuid, p_pickup boolean,
    p_street text, p_postal_code text, p_city text, p_country text,
    p_currency text, p_exchange_rate numeric, p_exchange_rate_table text, p_exchange_rate_date date,
    p_net_total numeric, p_lines jsonb, inout p_number text)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    p_number := app.next_document_number('SO', now());

    insert into app.orders (
        id, number, request_key, customer_id, pickup, street, postal_code, city, country,
        currency, exchange_rate, exchange_rate_table, exchange_rate_date, net_total, created_by)
    values (
        p_id, p_number, p_request_key, p_customer_id, p_pickup, p_street, p_postal_code, p_city, p_country,
        p_currency, p_exchange_rate, p_exchange_rate_table, p_exchange_rate_date, p_net_total, app.current_actor());

    -- The lines stay in the order in which they came.
    insert into app.order_lines (
        order_id, position, product_id, sku, product_name, vat_category, quantity, unit_price, discount, net)
    select p_id, line.position, line.product_id, line.sku, line.product_name, line.vat_category,
           line.quantity, line.unit_price, line.discount, line.net
    from rows from (jsonb_to_recordset(p_lines) as (
             product_id uuid, sku text, product_name text, vat_category text,
             quantity integer, unit_price numeric, discount numeric, net numeric))
         with ordinality as line (product_id, sku, product_name, vat_category,
                                  quantity, unit_price, discount, net, position);
end
$$;

grant execute on procedure app.order_create to erp_app;
