create or replace procedure app.account_password_set_temporary(
    p_id uuid, inout p_version bigint, p_password_hash text)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    update app.accounts
       set password_hash = p_password_hash,
           must_change_password = true,
           password_changed_at = now(),
           failed_sign_ins = 0,
           sign_in_locked_until = null,
           version = version + 1
     where id = p_id and version = p_version
    returning version into p_version;

    if not found then
        raise exception 'Account % has changed', p_id using errcode = 'ER002';
    end if;

    -- Whoever knew the old password is signed out.
    update app.sessions set ended_at = now() where account_id = p_id and ended_at is null;
end
$$;

grant execute on procedure app.account_password_set_temporary to erp_app;
