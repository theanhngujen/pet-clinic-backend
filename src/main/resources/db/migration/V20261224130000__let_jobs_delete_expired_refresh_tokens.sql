-- The clean-up job runs as the jobs role: it deletes refresh tokens once their 30 days are over.
grant usage on schema auth to phsms_jobs;
grant select, delete on auth.refresh_token to phsms_jobs;

-- The refresh tokens the job looks for every hour, however many still live.
create index refresh_token_expires_at_idx on auth.refresh_token (expires_at);
