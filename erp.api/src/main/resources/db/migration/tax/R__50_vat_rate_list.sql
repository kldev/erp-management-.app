create or replace view app.vat_rate_list as
select -- Hibernate does not accept char(2) as a text.
       rate.country::text as country,
       rate.category,
       rate.valid_from,
       rate.rate
from app.vat_rates rate;

grant select on app.vat_rate_list to erp_reader;
