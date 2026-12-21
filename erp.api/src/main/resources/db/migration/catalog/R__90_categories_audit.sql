create or replace function audit.log_category() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    perform audit.add_change('categories', coalesce(new.id, old.id), tg_op,
        jsonb_build_object('name', old.name, 'active', old.active),
        jsonb_build_object('name', new.name, 'active', new.active));
    return null;
end
$$;

create or replace trigger categories_audit
    after insert or update or delete on app.categories
    for each row execute function audit.log_category();
