create or replace procedure app.product_change(
    p_id uuid, inout p_version bigint, p_sku text, p_name text, p_description text, p_category_id uuid,
    p_price numeric, p_price_currency text, p_cost numeric, p_cost_currency text,
    p_vat_category text, p_low_stock_threshold integer)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    update app.products
       set sku = p_sku,
           name = p_name,
           description = p_description,
           category_id = p_category_id,
           price = p_price,
           price_currency = p_price_currency,
           cost = p_cost,
           cost_currency = p_cost_currency,
           vat_category = p_vat_category,
           low_stock_threshold = p_low_stock_threshold,
           version = version + 1
     where id = p_id and version = p_version
    returning version into p_version;

    if not found then
        raise exception 'Product % has changed', p_id using errcode = 'ER002';
    end if;
end
$$;

grant execute on procedure app.product_change to erp_app;
