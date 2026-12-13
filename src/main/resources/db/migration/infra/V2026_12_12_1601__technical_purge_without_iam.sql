-- J13: identity now purges its own tables through iam.purge_expired (Q12). The infrastructure part keeps
-- audit partitions ahead; later slices add their own purge functions in their own schemas.
create or replace function infra.run_technical_purge(p_now timestamptz) returns void language plpgsql as $$
begin
    perform audit.ensure_partitions(3);
end $$;
