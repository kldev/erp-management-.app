create schema app;
create schema audit;

grant usage on schema app to erp_app, erp_reader;

-- A new function or procedure is closed to everyone until its own file grants access.
alter default privileges revoke execute on routines from public;
