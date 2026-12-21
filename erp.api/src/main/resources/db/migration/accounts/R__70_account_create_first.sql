-- Creates an administrator only when there are no people, also when two instances start together.
create or replace procedure app.account_create_first(
    p_id uuid, p_email text, p_name text, p_password_hash text, inout p_created boolean)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    -- The second instance waits here and then sees the account of the first one.
    perform pg_advisory_xact_lock(hashtext('erp.administrators'));

    p_created := not exists (select from app.accounts where kind = 'person');
    if p_created then
        -- The password comes from the settings, so nobody else had to choose it: no change is required.
        insert into app.accounts (id, email, name, password_hash, must_change_password)
        values (p_id, p_email, p_name, p_password_hash, false);
        insert into app.account_roles (account_id, role) values (p_id, 'administrator');
    end if;
end
$$;

grant execute on procedure app.account_create_first to erp_app;
