-- Prolongs a valid session and returns the account with its current roles, or a null account.
create or replace procedure app.session_check(
    p_key_hash bytea, inout p_account_id uuid, inout p_roles text[], inout p_must_change_password boolean)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    update app.sessions session
       set last_used_at = now()
      from app.accounts account
     where session.key_hash = p_key_hash
       and session.ended_at is null
       and session.last_used_at > now() - interval '30 minutes'  -- used recently
       and session.created_at > now() - interval '8 hours'       -- and not signed in too long ago
       and account.id = session.account_id
       and account.status = 'active'
    returning account.id, account.must_change_password
      into p_account_id, p_must_change_password;

    -- Read each time, so a role taken away stops working with the next request.
    p_roles := array(select role from app.account_roles where account_id = p_account_id);
end
$$;

grant execute on procedure app.session_check to erp_app;
