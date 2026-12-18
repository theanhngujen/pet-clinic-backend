-- Closure Days: dates on which a Clinic accepts no Appointments, such as public holidays.
create table clinics.closure_day (
    id         uuid        primary key,
    clinic_id  uuid        not null references clinics.clinic (id),
    date       date        not null,
    created_at timestamptz not null,
    constraint closure_day_clinic_id_date_key unique (clinic_id, date)
);

-- An Admin removes a Closure Day by deleting it; no other record refers to one.
grant select, insert, delete on clinics.closure_day to phsms_app;
