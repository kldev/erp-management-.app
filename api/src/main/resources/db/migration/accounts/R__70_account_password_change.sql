-- The current password was compared outside the database, so its hash must still be the same.
create or replace procedure app.account_password_change(
    p_old_hash text, p_new_hash text, p_current_key_hash bytea, inout p_changed boolean)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    update app.accounts
       set password_hash = p_new_hash,
           must_change_password = false,
           password_changed_at = now(),
           failed_sign_ins = 0
     where id = app.current_actor()
       and password_hash = p_old_hash  -- not changed while the password was being compared
       and (sign_in_locked_until is null or sign_in_locked_until <= now());
    p_changed := found;

    if p_changed then
        -- The session that changed the password stays, all the others end.
        update app.sessions
           set ended_at = now()
         where account_id = app.current_actor()
           and key_hash <> p_current_key_hash
           and ended_at is null;
    end if;
end
$$;

grant execute on procedure app.account_password_change to erp_app;
