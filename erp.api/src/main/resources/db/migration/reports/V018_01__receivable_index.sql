-- Only a sent invoice waits for the payment. The paid ones, which are most of them, stay out of the index.
create index ix_invoice_unpaid on app.invoices (due_date) where status = 'sent';
