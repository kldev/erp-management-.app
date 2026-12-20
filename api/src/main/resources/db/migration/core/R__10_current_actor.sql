-- The person on whose behalf the current transaction runs. Called only by procedures and triggers.
create or replace function app.current_actor() returns uuid
    language plpgsql
    stable
    set search_path = ''
as $$
declare
    actor text := nullif(current_setting('erp.actor_id', true), '');
begin
    if actor is null then
        raise exception 'No actor in this transaction' using errcode = 'ER001';
    end if;
    return actor::uuid;
end
$$;
