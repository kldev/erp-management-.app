-- The actor's own hash, or null while signing in is suspended after wrong passwords.
create or replace procedure app.account_password_hash(inout p_password_hash text)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    select password_hash
      into p_password_hash
      from app.accounts
     where id = app.current_actor()
       and (sign_in_locked_until is null or sign_in_locked_until <= now());
end
$$;

grant execute on procedure app.account_password_hash to erp_app;
