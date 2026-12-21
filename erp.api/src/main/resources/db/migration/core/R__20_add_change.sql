-- Called by the audit trigger of each table. Keeps only the columns that really changed.
create or replace function audit.add_change(
    p_table text, p_row_id uuid, p_operation text, p_old jsonb, p_new jsonb) returns void
    language plpgsql
    set search_path = ''
as $$
declare
    changes jsonb;
begin
    select jsonb_object_agg(key, jsonb_build_object('old', p_old -> key, 'new', p_new -> key))
      into changes
      from jsonb_object_keys(p_new) key
     where p_old -> key is distinct from p_new -> key;

    -- Null when nothing that we follow has changed, e.g. only the version.
    if changes is not null then
        insert into audit.change_log (table_name, row_id, operation, changes, actor_id)
        values (p_table, p_row_id, lower(p_operation), changes, app.current_actor());
    end if;
end
$$;
