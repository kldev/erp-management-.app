create or replace procedure app.product_create(
    p_id uuid, p_sku text, p_name text, p_description text, p_category_id uuid,
    p_price numeric, p_price_currency text, p_cost numeric, p_cost_currency text,
    p_vat_category text, p_low_stock_threshold integer)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    insert into app.products (
        id, sku, name, description, category_id, price, price_currency, cost, cost_currency,
        vat_category, low_stock_threshold, created_by)
    values (
        p_id, p_sku, p_name, p_description, p_category_id, p_price, p_price_currency, p_cost, p_cost_currency,
        p_vat_category, p_low_stock_threshold, app.current_actor());
end
$$;

grant execute on procedure app.product_create to erp_app;
