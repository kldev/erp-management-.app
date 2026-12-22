-- The list of customers in its own order.
create index ix_customer_name on app.customers ((name collate "pl-x-icu"), id);
