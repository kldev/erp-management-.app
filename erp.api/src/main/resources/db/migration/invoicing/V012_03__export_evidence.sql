-- Documents saying that the goods of an invoice with 0% have left Poland.
create table app.export_evidence (
    id              uuid        primary key,
    invoice_id      uuid        not null references app.invoices,
    kind            text        not null check (kind in ('cmr', 'carrier_confirmation', 'buyer_confirmation', 'other')),
    document_number text        not null check (length(document_number) between 1 and 100),
    document_date   date        not null,
    added_at        timestamptz not null default now(),
    added_by        uuid        not null references app.accounts,
    -- Also the index for the evidence of one invoice.
    constraint uq_export_evidence unique (invoice_id, kind, document_number)
);
