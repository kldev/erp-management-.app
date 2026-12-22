-- The few drafts, among all the sent and paid invoices.
create index ix_invoice_draft on app.invoices (created_at desc, id desc) where status = 'draft';
-- Only these can have 0% VAT, so only these may miss the evidence of export.
create index ix_invoice_issued_abroad on app.invoices (created_at desc, id desc)
    where status in ('sent', 'paid') and delivery_country <> 'PL';
create index ix_invoice_line_intra_eu on app.invoice_lines (invoice_id) where tax_basis = 'intra_eu_supply';
