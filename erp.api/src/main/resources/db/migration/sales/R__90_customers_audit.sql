create or replace function audit.log_customer() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    perform audit.add_change('customers', coalesce(new.id, old.id), tg_op,
        jsonb_build_object('kind', old.kind,
                           'name', old.name,
                           'tax_country', old.tax_country,
                           'tax_number', old.tax_number,
                           'email', old.email,
                           'phone', old.phone,
                           'street', old.street,
                           'postal_code', old.postal_code,
                           'city', old.city,
                           'country', old.country,
                           'active', old.active),
        jsonb_build_object('kind', new.kind,
                           'name', new.name,
                           'tax_country', new.tax_country,
                           'tax_number', new.tax_number,
                           'email', new.email,
                           'phone', new.phone,
                           'street', new.street,
                           'postal_code', new.postal_code,
                           'city', new.city,
                           'country', new.country,
                           'active', new.active));
    return null;
end
$$;

create or replace trigger customers_audit
    after insert or update or delete on app.customers
    for each row execute function audit.log_customer();
