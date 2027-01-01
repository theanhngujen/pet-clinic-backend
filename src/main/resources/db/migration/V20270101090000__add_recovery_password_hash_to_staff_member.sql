-- The recovery password from the configuration that an Admin was given last, as a peppered BCrypt hash. It tells a start
-- of the application that this password was given already. Null for everyone who never needed one.
alter table staff.staff_member add column recovery_password_hash varchar(100);
