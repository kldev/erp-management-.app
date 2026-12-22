-- The only trace of evidence that somebody has removed.
create or replace function audit.log_export_evidence() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    perform audit.add_change('export_evidence', coalesce(new.id, old.id), tg_op,
        jsonb_build_object('invoice_id', old.invoice_id,
                           'kind', old.kind,
                           'document_number', old.document_number,
                           'document_date', old.document_date),
        jsonb_build_object('invoice_id', new.invoice_id,
                           'kind', new.kind,
                           'document_number', new.document_number,
                           'document_date', new.document_date));
    return null;
end
$$;

create or replace trigger export_evidence_audit
    after insert or update or delete on app.export_evidence
    for each row execute function audit.log_export_evidence();
