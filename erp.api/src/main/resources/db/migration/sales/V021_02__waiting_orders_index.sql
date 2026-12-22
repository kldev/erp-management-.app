-- The few orders that wait for shipping, among all the delivered ones.
create index ix_order_pending on app.orders (created_at desc, id desc) where status = 'pending';
