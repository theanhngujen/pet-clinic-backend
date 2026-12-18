-- Customers: the owners of Pets, identified by phone number and shared by every Clinic (ADR 0001).
create schema customers;

create table customers.customer (
    id           uuid         primary key,
    version      bigint       not null,
    -- Unknown for a Customer who signed up in the app before giving their name.
    name         varchar(200),
    -- E.164, such as +84901234567: the Customer's identity and lookup key, stored unencrypted (ADR 0005).
    phone_number varchar(16)  not null,
    email        varchar(254),
    address      varchar(500),
    created_at   timestamptz  not null,
    constraint customer_phone_number_key unique (phone_number)
);

-- A Customer's login to the mobile app, attached to the Customer whose phone number Firebase verified.
create table customers.customer_account (
    id          uuid        primary key,
    customer_id uuid        not null references customers.customer (id),
    created_at  timestamptz not null,
    constraint customer_account_customer_id_key unique (customer_id)
);

grant usage on schema customers to phsms_app;
-- Customers and Customer Accounts are never deleted.
grant select, insert, update on customers.customer to phsms_app;
grant select, insert on customers.customer_account to phsms_app;
