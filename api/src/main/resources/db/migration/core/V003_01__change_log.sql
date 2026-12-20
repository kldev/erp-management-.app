create table audit.change_log (
    id         bigint generated always as identity primary key,
    table_name text        not null,
    row_id     uuid        not null,
    operation  text        not null check (operation in ('insert', 'update', 'delete')),
    changes    jsonb       not null,
    actor_id   uuid        not null,
    changed_at timestamptz not null default now()
);
create index ix_change_log_row on audit.change_log (table_name, row_id, changed_at);
