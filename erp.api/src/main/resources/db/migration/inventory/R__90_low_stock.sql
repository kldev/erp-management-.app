-- Triggers and not calls in the procedures, so no way of changing the stock can forget the list.
create or replace function app.refresh_low_stock_of_items() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    perform app.low_stock_refresh(array(select product_id from changed));
    return null;
end
$$;

-- Once for all the lines of a document.
create or replace trigger stock_items_low_stock_insert
    after insert on app.stock_items
    referencing new table as changed
    for each statement execute function app.refresh_low_stock_of_items();

create or replace trigger stock_items_low_stock_update
    after update on app.stock_items
    referencing new table as changed
    for each statement execute function app.refresh_low_stock_of_items();

create or replace function app.refresh_low_stock_of_product() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    perform app.low_stock_refresh(array[new.id]);
    return null;
end
$$;

create or replace trigger products_low_stock_insert
    after insert on app.products
    for each row execute function app.refresh_low_stock_of_product();

create or replace trigger products_low_stock_update
    after update of low_stock_threshold on app.products
    for each row when (old.low_stock_threshold <> new.low_stock_threshold)
    execute function app.refresh_low_stock_of_product();
