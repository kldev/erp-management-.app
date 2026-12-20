create or replace function audit.log_account_role() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    perform audit.add_change('account_roles', coalesce(new.account_id, old.account_id), tg_op,
        jsonb_build_object('role', old.role),
        jsonb_build_object('role', new.role));
    return null;
end
$$;

create or replace trigger account_roles_audit
    after insert or update or delete on app.account_roles
    for each row execute function audit.log_account_role();
