-- The list of products in its own order. Without it each page sorts the names of the whole catalog.
create index ix_product_name on app.products ((name collate "pl-x-icu"), id);
