create or replace procedure app.probe_document_rename(p_id uuid, inout p_version bigint, p_number text)
    language plpgsql
    security definer
    set search_path = ''
as $$
begin
    update app.probe_document
       set number = p_number, version = version + 1
     where id = p_id and version = p_version
    returning version into p_version;

    if not found then
        raise exception 'Document % has changed', p_id using errcode = 'ER002';
    end if;
end
$$;

grant execute on procedure app.probe_document_rename to erp_app;
