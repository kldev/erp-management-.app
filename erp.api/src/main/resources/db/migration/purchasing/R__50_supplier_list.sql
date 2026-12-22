create or replace view app.supplier_list as
select supplier.id,
       -- Polish order, whatever the language of the database: Ł comes after L.
       supplier.name collate "pl-x-icu" as name,
       -- Hibernate does not accept char(2) as a text.
       supplier.tax_country::text as tax_country,
       supplier.tax_number,
       -- The number with the prefix used in the EU, only to be searched. Greece is GR but its prefix is EL.
       case supplier.tax_country when 'GR' then 'EL' else supplier.tax_country::text end
           || supplier.tax_number as tax_id,
       supplier.email,
       supplier.phone,
       supplier.street,
       supplier.postal_code,
       supplier.city,
       supplier.country::text as country,
       supplier.active,
       supplier.version
from app.suppliers supplier;

grant select on app.supplier_list to erp_reader;
