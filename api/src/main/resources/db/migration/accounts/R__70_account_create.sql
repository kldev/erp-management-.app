create or replace procedure app.account_create(
    p_id uuid, p_email text, p_name text, p_password_hash text, p_roles text[])
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    insert into app.accounts (id, email, name, password_hash, must_change_password)
    values (p_id, p_email, p_name, p_password_hash, true);

    insert into app.account_roles (account_id, role)
    select p_id, unnest(p_roles);
end
$$;

grant execute on procedure app.account_create to erp_app;
