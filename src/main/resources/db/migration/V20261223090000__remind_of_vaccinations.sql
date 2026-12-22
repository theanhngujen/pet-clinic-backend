-- Vaccination reminders: a notification three days before a Next Due Date, about the Vaccination it comes from.
alter table notifications.sent_notification
    drop constraint sent_notification_kind_check,
    add constraint sent_notification_kind_check
        check (kind in ('APPOINTMENT_REMINDER', 'INVOICE_READY', 'VACCINATION_REMINDER'));

-- The Next Due Dates of a few days, which the reminder job looks for every minute and the call list on request.
create index vaccination_next_due_date_idx on visits.vaccination (next_due_date);
