create or replace procedure app.session_end(p_key_hash bytea)
    language plpgsql
    security definer
    set search_path = ''
as $$
begin
    update app.sessions set ended_at = now() where key_hash = p_key_hash and ended_at is null;
end
$$;

grant execute on procedure app.session_end to erp_app;
