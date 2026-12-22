alter table app.invoice_lines
    drop constraint invoice_lines_tax_basis_check,
    add constraint ck_invoice_line_tax_basis check (tax_basis in ('domestic', 'intra_eu_supply')),
    -- Goods for a company in another EU country have 0%, whatever their category.
    add constraint ck_invoice_line_intra_eu check (tax_basis <> 'intra_eu_supply' or (vat_rate = 0 and vat = 0));

-- Every few seconds somebody asks which drafts wait for a check of the VAT number.
create index ix_invoice_draft_abroad on app.invoices (created_at)
    where status = 'draft' and delivery_country <> 'PL';
