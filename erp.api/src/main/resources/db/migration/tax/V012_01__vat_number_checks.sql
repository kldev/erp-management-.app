-- What was known about a number on one day. An invoice may be sent only with the result of its own day.
create table app.vat_number_checks (
    country      char(2)     not null,
    number       text        not null check (number <> ''),
    -- The day in Poland.
    checked_on   date        not null,
    valid        boolean     not null,
    checked_at   timestamptz not null default now(),
    source       text        not null check (source in ('vies', 'manual')),
    -- Only a confirmation without VIES has a person and a reason, and it is never negative.
    confirmed_by uuid        references app.accounts,
    note         text        check (length(note) between 1 and 200),
    primary key (country, number, checked_on),
    constraint ck_vat_number_check_source check (
        (source = 'vies' and confirmed_by is null and note is null)
        or (source = 'manual' and valid and confirmed_by is not null and note is not null))
);
