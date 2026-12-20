create or replace procedure app.account_roles_set(p_id uuid, inout p_version bigint, p_roles text[])
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    -- Two administrators could take the role from each other at the same moment. They change different
    -- rows, so a row lock would not stop them. This lock lets in one at a time until the transaction ends.
    perform pg_advisory_xact_lock(hashtext('erp.administrators'));

    update app.accounts
       set version = version + 1
     where id = p_id and version = p_version  -- nobody changed it since it was read
    returning version into p_version;

    if not found then
        raise exception 'Account % has changed', p_id using errcode = 'ER002';
    end if;

    -- Only the difference is written, so the history shows what really changed.
    delete from app.account_roles
     where account_id = p_id and role <> all (p_roles);

    insert into app.account_roles (account_id, role)
    select p_id, unnest(p_roles)
    on conflict do nothing;

    -- Checked after the change, so it sees the final roles.
    perform app.require_administrator();
end
$$;

grant execute on procedure app.account_roles_set to erp_app;
