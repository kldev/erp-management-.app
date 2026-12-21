create or replace view app.category_list as
select category.id,
       -- Polish order, whatever the language of the database: Ł comes after L.
       category.name collate "pl-x-icu" as name,
       category.active,
       category.version
from app.categories category;

grant select on app.category_list to erp_reader;
