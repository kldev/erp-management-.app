create or replace function audit.log_product() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    perform audit.add_change('products', coalesce(new.id, old.id), tg_op,
        jsonb_build_object('sku', old.sku,
                           'name', old.name,
                           'description', old.description,
                           'category_id', old.category_id,
                           'price', old.price,
                           'price_currency', old.price_currency,
                           'cost', old.cost,
                           'cost_currency', old.cost_currency,
                           'vat_category', old.vat_category,
                           'low_stock_threshold', old.low_stock_threshold,
                           'active', old.active),
        jsonb_build_object('sku', new.sku,
                           'name', new.name,
                           'description', new.description,
                           'category_id', new.category_id,
                           'price', new.price,
                           'price_currency', new.price_currency,
                           'cost', new.cost,
                           'cost_currency', new.cost_currency,
                           'vat_category', new.vat_category,
                           'low_stock_threshold', new.low_stock_threshold,
                           'active', new.active));
    return null;
end
$$;

create or replace trigger products_audit
    after insert or update or delete on app.products
    for each row execute function audit.log_product();
