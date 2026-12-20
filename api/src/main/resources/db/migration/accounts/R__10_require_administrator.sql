-- Called after a change, under the common lock, by procedures that can take an administrator away.
create or replace function app.require_administrator() returns void
    language plpgsql
    set search_path = ''
as $$
begin
    if not exists (
        select
        from app.account_roles role
        join app.accounts account on account.id = role.account_id
        -- A blocked administrator cannot help anybody.
        where role.role = 'administrator' and account.status = 'active'
    ) then
        raise exception 'No active administrator would be left' using errcode = 'ER004';
    end if;
end
$$;
