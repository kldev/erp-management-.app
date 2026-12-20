-- The actor's own hash, or null while signing in is suspended after wrong passwords.
create or replace procedure app.account_password_hash(inout p_password_hash text)
    language plpgsql
    security definer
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
