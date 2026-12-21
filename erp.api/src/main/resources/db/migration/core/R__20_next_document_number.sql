-- Only procedures may call it. The year is the one in Poland, whatever the time zone of the database.
create or replace function app.next_document_number(p_kind text, p_at timestamptz) returns text
    language plpgsql
    set search_path = ''
as $$
declare
    of_year integer := extract(year from p_at at time zone 'Europe/Warsaw');
    next_number integer;
begin
    -- From here on other documents of this kind and year wait for this transaction.
    insert into app.document_numbers as counter (kind, year, last_number)
    values (p_kind, of_year, 1)
    on conflict (kind, year) do update set last_number = counter.last_number + 1
    returning last_number into next_number;

    -- At least five digits, but a longer number is never cut.
    return format('%s-%s-%s', p_kind, of_year,
                  lpad(next_number::text, greatest(5, length(next_number::text)), '0'));
end
$$;
