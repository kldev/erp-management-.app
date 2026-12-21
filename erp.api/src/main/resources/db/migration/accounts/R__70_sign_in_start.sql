-- Returns nothing for an unknown or blocked account and while signing in is suspended.
create or replace procedure app.sign_in_start(
    p_email text, inout p_account_id uuid, inout p_password_hash text)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    select id, password_hash
      into p_account_id, p_password_hash
      from app.accounts
     where lower(email) = lower(p_email)
       and kind = 'person'
       and status = 'active'
       and (sign_in_locked_until is null or sign_in_locked_until <= now());
end
$$;

grant execute on procedure app.sign_in_start to erp_app;
