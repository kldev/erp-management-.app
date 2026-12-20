#!/usr/bin/env bash
# Creates the database and its three users, or updates them when they exist.
# Expects PGHOST, PGUSER and PGPASSWORD of a superuser, DB_NAME and the three passwords.
set -euo pipefail

: "${DB_NAME:?}" "${DB_OWNER_PASSWORD:?}" "${DB_APP_PASSWORD:?}" "${DB_READER_PASSWORD:?}"

psql --no-psqlrc --quiet --dbname postgres \
    --set ON_ERROR_STOP=1 \
    --set db_name="$DB_NAME" \
    --set owner_password="$DB_OWNER_PASSWORD" \
    --set app_password="$DB_APP_PASSWORD" \
    --set reader_password="$DB_READER_PASSWORD" <<'SQL'
select format('create role %I', name)
from unnest(array['erp_owner', 'erp_app', 'erp_reader']) name
where not exists (select from pg_roles where rolname = name)
\gexec

alter role erp_owner  login nosuperuser nocreatedb nocreaterole password :'owner_password';
alter role erp_app    login nosuperuser nocreatedb nocreaterole password :'app_password';
alter role erp_reader login nosuperuser nocreatedb nocreaterole password :'reader_password';

-- Limits belong to the users, so no connection can forget them.
alter role erp_app set statement_timeout = '5s';
alter role erp_app set lock_timeout = '2s';
alter role erp_app set idle_in_transaction_session_timeout = '10s';

alter role erp_reader set statement_timeout = '10s';
alter role erp_reader set idle_in_transaction_session_timeout = '10s';
alter role erp_reader set default_transaction_read_only = on;

select format('create database %I owner erp_owner', :'db_name')
where not exists (select from pg_database where datname = :'db_name')
\gexec

revoke all on database :"db_name" from public;
grant connect on database :"db_name" to erp_app, erp_reader;

\connect :"db_name"
revoke all on schema public from public;
SQL

echo "Database $DB_NAME and its users are ready."
