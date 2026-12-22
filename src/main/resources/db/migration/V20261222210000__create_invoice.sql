-- Billing: the Invoices of completed Visits, their payment and their Refund.
create schema billing;

create table billing.invoice (
    id              uuid         primary key,
    version         bigint       not null,
    -- Records of the visits, clinics and customers modules, referenced by id only (no cross-schema foreign keys). A
    -- Visit has exactly one Invoice.
    visit_id        uuid         not null constraint invoice_visit_id_key unique,
    clinic_id       uuid         not null,
    customer_id     uuid         not null,
    pet_id          uuid         not null,
    state           varchar(8)   not null,
    -- The Manual Discount in whole VND, why, and the staff member who gave it, referenced by id only.
    discount_amount bigint,
    discount_reason varchar(500),
    discounted_by   uuid,
    -- Whole VND: the lines less the Manual Discount, which is what the Customer pays.
    total           bigint       not null,
    issued_at       timestamptz  not null,
    payment_method  varchar(13),
    paid_at         timestamptz,
    -- The staff member who took the cash, referenced by id only.
    payment_taken_by uuid,
    refund_method   varchar(13),
    refund_reason   varchar(500),
    refunded_at     timestamptz,
    -- The staff member who recorded the Refund, referenced by id only.
    refunded_by     uuid,
    constraint invoice_state_check check (state in ('UNPAID', 'PAID', 'REFUNDED')),
    constraint invoice_discount_amount_check check (discount_amount > 0),
    constraint invoice_discount_check
        check (num_nulls(discount_amount, discount_reason, discounted_by) in (0, 3)),
    constraint invoice_total_check check (total >= 0),
    constraint invoice_payment_method_check check (payment_method in ('CASH', 'BANK_TRANSFER')),
    constraint invoice_paid_check
        check (num_nulls(payment_method, paid_at) = case when state = 'UNPAID' then 2 else 0 end),
    constraint invoice_payment_taken_by_check
        check ((payment_taken_by is not null) = (payment_method is not null and payment_method = 'CASH')),
    constraint invoice_refund_method_check check (refund_method in ('CASH', 'BANK_TRANSFER')),
    constraint invoice_refunded_check
        check (num_nulls(refund_method, refund_reason, refunded_at, refunded_by)
            = case when state = 'REFUNDED' then 0 else 4 end)
);

-- The Invoices of a Customer, latest first.
create index invoice_customer_id_issued_at_idx on billing.invoice (customer_id, issued_at desc);

create table billing.invoice_line (
    invoice_id            uuid         not null references billing.invoice (id),
    position              integer      not null,
    -- The Service performed or the prescribed Medicine of the visits module it charges, referenced by id only.
    id                    uuid         not null,
    kind                  varchar(8)   not null,
    name                  varchar(200) not null,
    -- Why a Veterinarian charges another price than the list price of the Service.
    price_override_reason varchar(500),
    -- Zero once Customer Service Staff took the line off the Invoice.
    quantity              integer      not null,
    -- Whole VND.
    unit_price            bigint       not null,
    primary key (invoice_id, position),
    constraint invoice_line_id_key unique (invoice_id, id),
    constraint invoice_line_kind_check check (kind in ('SERVICE', 'MEDICINE')),
    constraint invoice_line_quantity_check check (quantity >= 0 and (kind = 'MEDICINE' or quantity <= 1)),
    constraint invoice_line_unit_price_check check (unit_price >= 0)
);

grant usage on schema billing to phsms_app;
-- Invoices and their lines are never deleted.
grant select, insert, update on billing.invoice to phsms_app;
grant select, insert, update on billing.invoice_line to phsms_app;
