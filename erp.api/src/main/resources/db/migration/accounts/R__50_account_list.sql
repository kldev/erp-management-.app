-- Only people: nobody can do anything with the system account.
create or replace view app.account_list as
select account.id,
       account.email,
       account.name,
       account.status,
       array(select role.role
             from app.account_roles role
             where role.account_id = account.id
             order by role.role) as roles,
       account.must_change_password,
       account.version
from app.accounts account
where account.kind = 'person';

grant select on app.account_list to erp_reader;
