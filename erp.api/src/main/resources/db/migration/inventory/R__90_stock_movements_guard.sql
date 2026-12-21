create or replace function app.refuse_movement_change() returns trigger
    language plpgsql
    set search_path = ''
as $$
begin
    raise exception 'A stock movement never changes, add another one';
end
$$;

-- Privileges are not enough: procedures run with the rights of the owner.
create or replace trigger stock_movements_guard
    before update or delete on app.stock_movements
    for each row execute function app.refuse_movement_change();
