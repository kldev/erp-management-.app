-- A new rate is a new row with its first day, added by a migration. Old documents keep their own copy.
create table app.vat_rates (
    country    char(2)       not null,
    category   text          not null check (category in ('standard', 'reduced', 'super_reduced', 'zero')),
    valid_from date          not null,
    rate       numeric(5, 2) not null check (rate between 0 and 100),
    primary key (country, category, valid_from)
);

insert into app.vat_rates (country, category, valid_from, rate)
values ('PL', 'standard', '2011-01-01', 23),
       ('PL', 'reduced', '2011-01-01', 8),
       ('PL', 'super_reduced', '2011-01-01', 5),
       ('PL', 'zero', '2011-01-01', 0);
