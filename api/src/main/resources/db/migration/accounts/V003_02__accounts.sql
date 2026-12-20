create table app.accounts (
    id                   uuid primary key,
    email                text        not null,
    name                 text        not null,
    password_hash        text        not null,
    must_change_password boolean     not null,
    password_changed_at  timestamptz not null default now(),
    status               text        not null default 'active' check (status in ('active', 'blocked')),
    failed_sign_ins      integer     not null default 0,
    sign_in_locked_until timestamptz,
    version              bigint      not null default 1
);
-- The application knows this name and turns a violation into a refusal.
create unique index ux_account_email on app.accounts (lower(email));

create table app.account_roles (
    account_id uuid not null references app.accounts,
    role       text not null
        check (role in ('administrator', 'sales', 'warehouse', 'purchasing', 'finance', 'hr')),
    primary key (account_id, role)
);

create table app.sessions (
    key_hash     bytea primary key,  -- SHA-256; the key itself is only in the cookie
    account_id   uuid        not null references app.accounts,
    created_at   timestamptz not null default now(),
    last_used_at timestamptz not null default now(),
    ended_at     timestamptz
);
-- For ending all the open sessions of one account.
create index ix_session_open on app.sessions (account_id) where ended_at is null;
