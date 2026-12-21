-- For views that show the author of a change. Has also the system account.
create or replace view app.account_name as
select account.id,
       account.name
from app.accounts account;
