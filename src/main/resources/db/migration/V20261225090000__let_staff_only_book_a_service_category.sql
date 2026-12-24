-- Whether only staff book Appointments of the Service Category, as for surgery; Customers phone the Clinic instead.
alter table catalog.service_category add column booked_by_staff_only boolean not null default false;
alter table catalog.service_category alter column booked_by_staff_only drop default;
