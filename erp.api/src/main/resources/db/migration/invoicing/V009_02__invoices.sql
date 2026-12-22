-- The checks only guard against a bug in the application, which refuses wrong data earlier.
create table app.invoices (
    id                uuid primary key,
    -- Given when the invoice is sent, so a deleted draft leaves no gap.
    number            text unique,
    -- Empty when the invoice is not for an order, e.g. for a service.
    order_id          uuid references app.orders,
    customer_id       uuid           not null references app.customers,
    status            text           not null default 'draft',
    -- A copy of the customer from the day of sending. A draft shows the current one instead.
    buyer_kind        text check (buyer_kind in ('company', 'person')),
    buyer_name        text,
    buyer_tax_country char(2),
    buyer_tax_number  text,
    buyer_street      text,
    buyer_postal_code text,
    buyer_city        text,
    buyer_country     char(2),
    delivery_country  char(2)        not null,
    currency          char(3)        not null,
    -- Days in Poland.
    issue_date        date,
    due_date          date           not null,
    net_total         numeric(18, 2) not null check (net_total >= 0),
    vat_total         numeric(18, 2) not null check (vat_total >= 0),
    gross_total       numeric(18, 2) not null,
    paid_at           timestamptz,
    cancelled_at      timestamptz,
    version           bigint         not null default 1,
    created_at        timestamptz    not null default now(),
    created_by        uuid           not null references app.accounts,
    constraint ck_invoice_gross check (gross_total = net_total + vat_total),
    constraint ck_invoice_due_date check (due_date >= issue_date),
    -- Sending fills in all of these at once.
    constraint ck_invoice_sent check (
        num_nonnulls(number, issue_date, buyer_kind, buyer_name,
                     buyer_street, buyer_postal_code, buyer_city, buyer_country)
            = any (case status when 'draft' then array [0] when 'cancelled' then array [0, 8] else array [8] end)),
    -- As with customers: a company has the whole tax number, a person and a draft have none.
    constraint ck_invoice_buyer_tax_number check (
        (buyer_tax_country is not null) = (buyer_kind is not distinct from 'company')
            and (buyer_tax_number is not null) = (buyer_kind is not distinct from 'company')),
    constraint ck_invoice_status check (
        case status
            when 'draft' then num_nonnulls(paid_at, cancelled_at) = 0
            when 'sent' then num_nonnulls(paid_at, cancelled_at) = 0
            when 'paid' then paid_at is not null and cancelled_at is null
            when 'cancelled' then cancelled_at is not null and paid_at is null
            else false
        end)
);
-- The application knows this name. One active invoice for an order, any number of cancelled ones.
create unique index ux_invoice_active_order on app.invoices (order_id) where status <> 'cancelled';
create index ix_invoice_created on app.invoices (created_at desc, id desc);
create index ix_invoice_customer on app.invoices (customer_id, created_at desc, id desc);

create table app.invoice_lines (
    invoice_id   uuid           not null references app.invoices,
    position     integer        not null check (position > 0),
    -- Only a line from an order has it.
    sku          text,
    name         text           not null,
    vat_category text           not null check (vat_category in ('standard', 'reduced', 'super_reduced', 'zero')),
    quantity     integer        not null check (quantity > 0),
    unit_price   numeric(18, 2) not null check (unit_price >= 0),
    discount     numeric(5, 2)  not null check (discount between 0 and 100),
    net          numeric(18, 2) not null check (net >= 0),
    -- The tax decision: the rate in percent, the country it comes from and why.
    vat_rate     numeric(5, 2)  not null check (vat_rate between 0 and 100),
    vat_country  char(2)        not null,
    tax_basis    text           not null check (tax_basis in ('domestic')),
    vat          numeric(18, 2) not null check (vat >= 0),
    gross        numeric(18, 2) not null,
    primary key (invoice_id, position),
    constraint ck_invoice_line_gross check (gross = net + vat)
);
