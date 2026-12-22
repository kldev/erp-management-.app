create or replace procedure app.export_evidence_remove(p_id uuid, p_invoice_id uuid, inout p_version bigint)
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

    delete from app.export_evidence where id = p_id and invoice_id = p_invoice_id;
end
$$;

grant execute on procedure app.export_evidence_remove to erp_app;
