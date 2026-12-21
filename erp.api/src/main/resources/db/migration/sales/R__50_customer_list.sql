create or replace view app.customer_list as
select customer.id,
       customer.kind,
       -- Polish order, whatever the language of the database: Ł comes after L.
       customer.name collate "pl-x-icu" as name,
       -- Hibernate does not accept char(2) as a text.
       customer.tax_country::text as tax_country,
       customer.tax_number,
       -- The number with the prefix used in the EU, only to be searched. Greece is GR but its prefix is EL.
       case customer.tax_country when 'GR' then 'EL' else customer.tax_country::text end
           || customer.tax_number as tax_id,
       customer.email,
       customer.phone,
       customer.street,
       customer.postal_code,
       customer.city,
       customer.country::text as country,
       customer.active,
       customer.version
from app.customers customer;

grant select on app.customer_list to erp_reader;
