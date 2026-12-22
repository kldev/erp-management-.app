-- The sales of a period. Drafts and cancelled invoices are never a part of it.
create index ix_invoice_issued on app.invoices (issue_date) where status in ('sent', 'paid');
