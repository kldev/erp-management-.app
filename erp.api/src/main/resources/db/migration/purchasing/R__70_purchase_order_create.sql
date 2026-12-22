create or replace procedure app.purchase_order_create(
    p_id uuid, p_request_key uuid, p_request_digest text, p_supplier_id uuid,
    p_currency text, p_net_total numeric, p_lines jsonb, inout p_number text)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    p_number := app.next_document_number('PO', now());

    insert into app.purchase_orders (
        id, number, request_key, request_digest, supplier_id, author_id, currency, net_total, created_by)
    values (
        p_id, p_number, p_request_key, p_request_digest, p_supplier_id, app.current_actor(),
        p_currency, p_net_total, app.current_actor());

    perform app.replace_purchase_order_lines(p_id, p_lines);
end
$$;

grant execute on procedure app.purchase_order_create to erp_app;
