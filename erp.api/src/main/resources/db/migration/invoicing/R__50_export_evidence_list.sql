create or replace view app.export_evidence_list as
select evidence.id,
       evidence.invoice_id,
       evidence.kind,
       evidence.document_number,
       evidence.document_date,
       evidence.added_at,
       author.name as added_by_name
from app.export_evidence evidence
join app.account_name author on author.id = evidence.added_by;

grant select on app.export_evidence_list to erp_reader;
