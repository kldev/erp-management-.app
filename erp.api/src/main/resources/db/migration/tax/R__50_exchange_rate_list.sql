create or replace view app.exchange_rate_list as
select -- Hibernate does not accept char(3) as a text.
       rate.currency::text as currency,
       rate.document_day,
       rate.rate,
       rate.table_number,
       rate.published_on
from app.exchange_rates rate;

grant select on app.exchange_rate_list to erp_reader;
