-- Without the hash and the counter of wrong passwords.
create or replace function audit.log_account() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    perform audit.add_change('accounts', coalesce(new.id, old.id), tg_op,
        jsonb_build_object('email', old.email, 'name', old.name, 'status', old.status,
                           'password_changed_at', old.password_changed_at),
        jsonb_build_object('email', new.email, 'name', new.name, 'status', new.status,
                           'password_changed_at', new.password_changed_at));
    return null;
end
$$;

create or replace trigger accounts_audit
    after insert or update or delete on app.accounts
    for each row execute function audit.log_account();
