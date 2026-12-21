alter table app.accounts
    add column kind text not null default 'person' check (kind in ('person', 'system'));

alter table app.accounts alter column password_hash drop not null;

-- Without a hash nobody can sign in, whatever the application does, and every person has one.
alter table app.accounts add constraint ck_account_password
    check ((kind = 'system') = (password_hash is null));

create unique index ux_account_system on app.accounts (kind) where kind = 'system';

-- In a database already in use the audit trigger works here too, and it needs an author.
select set_config('erp.actor_id', '00000000-0000-7000-8000-000000000001', true);

-- The author of changes that no person makes, e.g. sample data. The domain .invalid never exists.
insert into app.accounts (id, kind, email, name, password_hash, must_change_password)
values ('00000000-0000-7000-8000-000000000001', 'system', 'system@erp.invalid', 'System', null, false);
