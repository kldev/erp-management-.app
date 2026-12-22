create or replace procedure app.export_evidence_add(
    p_id uuid, p_invoice_id uuid, p_kind text, p_document_number text, p_document_date date,
    inout p_version bigint)
    language plpgsql
    security definer
    set search_path = ''
as $$
begin
    -- The new version of the invoice stops another change of it at the same moment, e.g. a cancellation.
    update app.invoices
       set version = version + 1
     where id = p_invoice_id and version = p_version
    returning version into p_version;

    if not found then
        raise exception 'Invoice % has changed', p_invoice_id using errcode = 'ER002';
    end if;

    insert into app.export_evidence (id, invoice_id, kind, document_number, document_date, added_by)
    values (p_id, p_invoice_id, p_kind, p_document_number, p_document_date, app.current_actor());
end
$$;

grant execute on procedure app.export_evidence_add to erp_app;
