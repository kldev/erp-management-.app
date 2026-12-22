-- The few purchases that wait for the approval or for the goods, among all the received ones.
create index ix_purchase_order_waiting on app.purchase_orders (status, created_at desc, id desc)
    where status in ('submitted', 'approved');
