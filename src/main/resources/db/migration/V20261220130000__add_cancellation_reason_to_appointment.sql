-- Why Customer Service Staff cancelled the Appointment. An Appointment its Customer cancelled has none.
alter table scheduling.appointment
    add column cancellation_reason varchar(500),
    add constraint appointment_cancellation_reason_check
        check (cancellation_reason is null or state = 'CANCELLED');
