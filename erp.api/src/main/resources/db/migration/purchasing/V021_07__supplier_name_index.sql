-- The list of suppliers in its own order.
create index ix_supplier_name on app.suppliers ((name collate "pl-x-icu"), id);
