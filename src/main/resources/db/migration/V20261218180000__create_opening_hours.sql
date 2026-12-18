-- Opening Hours: the hours a Clinic accepts Appointments on each day of the week, local time in Asia/Ho_Chi_Minh.
-- A day of the week without a row is closed.
create table clinics.opening_hours (
    clinic_id   uuid        not null references clinics.clinic (id),
    day_of_week varchar(9)  not null,
    opens_at    time        not null,
    closes_at   time        not null,
    primary key (clinic_id, day_of_week),
    constraint opening_hours_day_of_week_check
        check (day_of_week in ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    constraint opening_hours_closes_at_check check (closes_at > opens_at)
);

-- Setting a Clinic's Opening Hours replaces the rows of the days that changed.
grant select, insert, update, delete on clinics.opening_hours to phsms_app;
