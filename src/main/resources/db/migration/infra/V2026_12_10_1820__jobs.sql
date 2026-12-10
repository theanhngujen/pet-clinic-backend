-- Scheduler infrastructure (ADR-008, SDS 08 §3): ShedLock table and the J13 technical purge.

create table infra.shedlock (
    name       varchar(64)  primary key,
    lock_until timestamptz  not null,
    locked_at  timestamptz  not null,
    locked_by  varchar(255) not null
);
grant select, insert, update on infra.shedlock to phsms_jobs;

-- J13 (daily 03:00): purge technical rows past retention and keep audit partitions ahead.
-- Later slices extend this function with their own tables (idempotency records, delivery attempts …).
create function infra.run_technical_purge(p_now timestamptz) returns void language plpgsql as $$
begin
    -- OTP challenges > 1 day (SDS 08 J13).
    delete from iam.otp_challenge where expires_at < p_now - interval '1 day';
    perform audit.ensure_partitions(3);
end $$;
revoke execute on function infra.run_technical_purge(timestamptz) from public;
grant execute on function infra.run_technical_purge(timestamptz) to phsms_jobs;
