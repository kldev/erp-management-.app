create or replace procedure app.category_create(p_id uuid, p_name text)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    insert into app.categories (id, name, created_by)
    values (p_id, p_name, app.current_actor());
end
$$;

grant execute on procedure app.category_create to erp_app;
