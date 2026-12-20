create table app.probe_document (
    id          uuid primary key,
    number      text not null constraint probe_document_number_key unique,
    status      text not null check (status in ('draft', 'approved', 'cancelled')),
    approved_by uuid,
    version     bigint not null default 1
);

create table app.probe_stock (
    product  text primary key,
    quantity integer not null check (quantity >= 0)
);
