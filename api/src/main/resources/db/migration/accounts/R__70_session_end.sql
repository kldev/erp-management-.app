create or replace procedure app.session_end(p_key_hash bytea)
    language plpgsql
    -- Runs with the rights of its owner, so erp_app needs only EXECUTE and never touches the tables.
    security definer
    -- Names must carry their schema, so nobody can slip in an object of the same name.
    set search_path = ''
as $$
begin
    update app.sessions set ended_at = now() where key_hash = p_key_hash and ended_at is null;
end
$$;

grant execute on procedure app.session_end to erp_app;
