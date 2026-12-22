-- The rate from the issue date. It only says how much the VAT is in PLN, the other amounts stay in EUR.
alter table app.invoices
    add column exchange_rate       numeric(10, 4) check (exchange_rate > 0),
    add column exchange_rate_table text,
    add column exchange_rate_date  date,
    -- A draft has none, and so has an invoice cancelled before it was sent.
    add constraint ck_invoice_exchange_rate check (
        num_nonnulls(exchange_rate, exchange_rate_table, exchange_rate_date)
            = case when currency = 'EUR' and number is not null then 3 else 0 end),
    add constraint ck_invoice_currency check (currency in ('PLN', 'EUR'));

alter table app.invoice_lines add column vat_pln numeric(18, 2) check (vat_pln >= 0);

-- With other parameters they would be second procedures next to the old ones.
drop procedure if exists app.invoice_change(uuid, uuid, date, numeric, numeric, numeric, jsonb, bigint);
drop procedure if exists app.invoice_send(
    uuid, date, text, text, text, text, text, text, text, text, numeric, numeric, numeric, jsonb, bigint, text);
