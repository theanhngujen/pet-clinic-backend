-- A deactivated staff member can no longer sign in, and their access tokens stop working.
alter table staff.staff_member add column active boolean not null default true;
alter table staff.staff_member alter column active drop default;
