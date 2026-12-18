-- Scheduled-job infrastructure: ShedLock's lock table, written only by the jobs role.
create schema jobs;

create table jobs.shedlock (
    name       varchar(64)  primary key,
    lock_until timestamptz  not null,
    locked_at  timestamptz  not null,
    locked_by  varchar(255) not null
);

grant usage on schema jobs to phsms_jobs;
grant select, insert, update on jobs.shedlock to phsms_jobs;
