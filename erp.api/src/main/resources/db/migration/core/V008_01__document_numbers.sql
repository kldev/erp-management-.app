-- The last number of each kind of document in each year. A sequence would not start again in January.
create table app.document_numbers (
    kind        text    not null check (kind in ('SO', 'PO', 'INV')),
    year        integer not null,
    last_number integer not null,
    primary key (kind, year)
);
