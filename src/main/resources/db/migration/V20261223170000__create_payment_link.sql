-- Billing: the PayOS Payment Links of Unpaid Invoices. A closed one is kept, since its transfer may still arrive.
create table billing.payment_link (
    -- What PayOS calls the Payment Link by, and repeats when it confirms the transfer.
    order_code   bigint        primary key,
    version      bigint        not null,
    invoice_id   uuid          not null references billing.invoice (id),
    -- Whole VND: the total of the Invoice when the link was created.
    amount       bigint        not null,
    state        varchar(9)    not null,
    checkout_url varchar(2000) not null,
    -- The text the QR code holds.
    qr_code      varchar(2000) not null,
    created_at   timestamptz   not null,
    constraint payment_link_amount_check check (amount > 0),
    constraint payment_link_state_check check (state in ('OPEN', 'PAID', 'CANCELLED'))
);

-- An Invoice has at most one open link, so its Customer cannot pay it twice.
create unique index payment_link_open_invoice_id_key on billing.payment_link (invoice_id) where state = 'OPEN';

-- Payment Links are never deleted.
grant select, insert, update on billing.payment_link to phsms_app;
