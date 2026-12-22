create or replace function app.refuse_invoice_change() returns trigger
    language plpgsql
    set search_path = ''
as $$
declare
    of_status text[] := array ['status', 'paid_at', 'cancelled_at', 'version'];
begin
    -- Compares all other columns, also those added later.
    if old.status <> 'draft'
        and (tg_op = 'DELETE' or to_jsonb(new) - of_status <> to_jsonb(old) - of_status) then
        raise exception 'Only a draft of an invoice can change or be deleted';
    end if;
    if tg_op = 'DELETE' then
        return old;
    end if;
    return new;
end
$$;

create or replace function app.refuse_invoice_line_change() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    if exists (select from app.invoices
                where id in (old.invoice_id, new.invoice_id) and status <> 'draft') then
        raise exception 'Only lines of a draft can change';
    end if;
    if tg_op = 'DELETE' then
        return old;
    end if;
    return new;
end
$$;

-- Privileges are not enough: procedures run with the rights of the owner.
create or replace trigger invoices_guard
    before update or delete on app.invoices
    for each row execute function app.refuse_invoice_change();

create or replace trigger invoice_lines_guard
    before insert or update or delete on app.invoice_lines
    for each row execute function app.refuse_invoice_line_change();
