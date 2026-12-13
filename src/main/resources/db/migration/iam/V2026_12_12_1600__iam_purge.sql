-- Identity cleans its own technical rows (Q12, Q21): the identity part of J13 (SDS 08 §3).
-- OTP challenges and refresh tokens are dropped one day after they expired; sessions stay for the audit trail.
create function iam.purge_expired(p_now timestamptz) returns void language plpgsql as $$
begin
    delete from iam.otp_challenge where expires_at < p_now - interval '1 day';
    delete from iam.refresh_token where expires_at < p_now - interval '1 day';
end $$;
revoke execute on function iam.purge_expired(timestamptz) from public;
grant execute on function iam.purge_expired(timestamptz) to phsms_jobs;
