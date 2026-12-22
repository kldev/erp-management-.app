create or replace view app.vat_number_check_list as
select -- Hibernate does not accept char(2) as a text.
       checked.country::text as country,
       checked.number,
       checked.checked_on,
       checked.valid
from app.vat_number_checks checked;

grant select on app.vat_number_check_list to erp_reader;
