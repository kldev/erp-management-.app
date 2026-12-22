create or replace function app.refuse_purchase_order_change() returns trigger
    language plpgsql
    set search_path = ''
as $$
declare
    of_status text[] := array ['status', 'submitted_at', 'approved_by', 'approved_at',
                               'received_by', 'received_at', 'cancelled_at', 'version'];
begin
    -- Compares all other columns, also those added later.
    if old.status <> 'draft'
        and (tg_op = 'DELETE' or to_jsonb(new) - of_status <> to_jsonb(old) - of_status) then
        raise exception 'Only a draft of a purchase can change or be deleted';
    end if;
    if tg_op = 'DELETE' then
        return old;
    end if;
    -- A repeated request is recognized by them, whatever has happened to the draft.
    if (new.number, new.request_key, new.request_digest, new.created_by)
        is distinct from (old.number, old.request_key, old.request_digest, old.created_by) then
        raise exception 'Only a new purchase gets its number and request key';
    end if;
    return new;
end
$$;

create or replace function app.refuse_purchase_order_line_change() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    if exists (select from app.purchase_orders
                where id in (old.purchase_order_id, new.purchase_order_id) and status <> 'draft') then
        raise exception 'Only lines of a draft can change';
    end if;
    if tg_op = 'DELETE' then
        return old;
    end if;
    return new;
end
$$;

-- Privileges are not enough: procedures run with the rights of the owner.
create or replace trigger purchase_orders_guard
    before update or delete on app.purchase_orders
    for each row execute function app.refuse_purchase_order_change();

create or replace trigger purchase_order_lines_guard
    before insert or update or delete on app.purchase_order_lines
    for each row execute function app.refuse_purchase_order_line_change();
