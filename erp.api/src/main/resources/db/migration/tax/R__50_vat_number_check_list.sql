create or replace view app.vat_number_check_list as
select -- Hibernate does not accept char(2) as a text.
       checked.country::text as country,
       checked.number,
       checked.checked_on,
       checked.valid,
       checked.checked_at,
       person.name           as confirmed_by_name,
       checked.note
from app.vat_number_checks checked
left join app.account_name person on person.id = checked.confirmed_by;

grant select on app.vat_number_check_list to erp_reader;
