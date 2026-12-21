create or replace procedure app.category_set_active(p_id uuid, inout p_version bigint, p_active boolean)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    update app.categories
       set active = p_active, version = version + 1
     where id = p_id and version = p_version
    returning version into p_version;

    if not found then
        raise exception 'Category % has changed', p_id using errcode = 'ER002';
    end if;
end
$$;

grant execute on procedure app.category_set_active to erp_app;
