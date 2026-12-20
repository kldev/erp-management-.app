-- The password was compared outside the database, so everything is checked again here.
create or replace procedure app.session_open(
    p_account_id uuid, p_password_hash text, p_key_hash bytea, inout p_opened boolean)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    -- Locks the account: blocking it at the same moment waits and then ends this session as well.
    update app.accounts
       set failed_sign_ins = 0, sign_in_locked_until = null
     where id = p_account_id
       and password_hash = p_password_hash
       and status = 'active'
       and (sign_in_locked_until is null or sign_in_locked_until <= now());
    p_opened := found;

    if p_opened then
        insert into app.sessions (key_hash, account_id) values (p_key_hash, p_account_id);
    end if;
end
$$;

grant execute on procedure app.session_open to erp_app;
