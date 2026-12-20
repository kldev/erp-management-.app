create or replace view app.probe_document_list as
select id, number, status, version
from app.probe_document;

grant select on app.probe_document_list to erp_reader;
