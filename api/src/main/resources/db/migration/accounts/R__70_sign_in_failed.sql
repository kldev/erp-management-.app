-- The fifth wrong password in a row suspends signing in. One statement, so parallel attempts count.
create or replace procedure app.sign_in_failed(p_account_id uuid)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    update app.accounts
       set failed_sign_ins = case when failed_sign_ins >= 4 then 0 else failed_sign_ins + 1 end,
           sign_in_locked_until = case when failed_sign_ins >= 4 then now() + interval '15 minutes' end
     where id = p_account_id
       -- Attempts during the suspension do not prolong it.
       and (sign_in_locked_until is null or sign_in_locked_until <= now());
end
$$;

grant execute on procedure app.sign_in_failed to erp_app;
