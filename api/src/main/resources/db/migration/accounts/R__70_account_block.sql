create or replace procedure app.account_block(p_id uuid, inout p_version bigint)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    -- The same lock as when roles change: blocking can take the last administrator away too.
    perform pg_advisory_xact_lock(hashtext('erp.administrators'));

    update app.accounts
       set status = 'blocked', version = version + 1
     where id = p_id and version = p_version
    returning version into p_version;

    if not found then
        raise exception 'Account % has changed', p_id using errcode = 'ER002';
    end if;

    perform app.require_administrator();

    -- The person is signed out everywhere at once.
    update app.sessions set ended_at = now() where account_id = p_id and ended_at is null;
end
$$;

grant execute on procedure app.account_block to erp_app;
