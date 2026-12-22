-- Notifications: the devices that receive them and which ones were sent.
create schema notifications;

create table notifications.device (
    id            uuid          primary key,
    -- A record of the customers module, referenced by id only (no cross-schema foreign keys). A Customer gets
    -- notifications on one device: the one they registered last.
    customer_id   uuid          not null constraint device_customer_id_key unique,
    -- Where Firebase Cloud Messaging delivers to. A device belongs to the Customer who registered it last.
    push_token    varchar(1024) not null constraint device_push_token_key unique,
    -- The language of the app on the device, which its notifications are written in.
    language      varchar(10)   not null,
    registered_at timestamptz   not null,
    constraint device_language_check check (language in ('VIETNAMESE', 'ENGLISH'))
);

-- What each notification was about, so none is sent twice.
create table notifications.sent_notification (
    id          uuid        primary key,
    kind        varchar(20) not null,
    -- The Appointment of a reminder, or the Invoice of an Invoice-ready notification; referenced by id only.
    subject_id  uuid        not null,
    customer_id uuid        not null,
    sent_at     timestamptz not null,
    constraint sent_notification_kind_check check (kind in ('APPOINTMENT_REMINDER', 'INVOICE_READY')),
    constraint sent_notification_kind_subject_id_key unique (kind, subject_id)
);

grant usage on schema notifications to phsms_app, phsms_jobs;
grant select, insert, update, delete on notifications.device to phsms_app;
-- A sent notification is never changed.
grant select, insert on notifications.sent_notification to phsms_app;
-- The reminder jobs run as the jobs role. They remove a device that notifications no longer reach.
grant select, delete on notifications.device to phsms_jobs;
grant select, insert on notifications.sent_notification to phsms_jobs;
