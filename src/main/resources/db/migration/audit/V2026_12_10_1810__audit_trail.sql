-- Audit trail (SDS 03 §5.9, SDS 06 §8, NFR-AUD-01). Insert-only, range-partitioned by month,
-- sealed in batches into a SHA-256 hash chain by J10.
create schema audit;

create table audit.audit_event (
    seq                  bigserial,
    occurred_at          timestamptz not null,
    xact_id              xid8        not null default pg_current_xact_id(),
    id                   uuid        not null,
    org_id               uuid,
    actor_user_id        uuid,
    actor_context        jsonb,
    break_glass_grant_id uuid,
    action               text        not null,
    target_type          text        not null,
    target_id            uuid,
    pet_id               uuid,
    outcome              text        not null,
    reason               text,
    change_summary       jsonb,
    request_id           text        not null,
    ip_hash              text,
    constraint pk_audit_event primary key (seq, occurred_at),
    constraint ck_audit_event_outcome check (outcome in ('SUCCESS', 'DENIED', 'FAILURE'))
) partition by range (occurred_at);

-- NFR-AUD-03 query paths.
create index ix_audit_event_org_time on audit.audit_event (org_id, occurred_at);
create index ix_audit_event_org_target on audit.audit_event (org_id, target_type, target_id);
create index ix_audit_event_org_actor on audit.audit_event (org_id, actor_user_id, occurred_at);
create index ix_audit_event_pet on audit.audit_event (pet_id, occurred_at);

-- Monthly partitions from the current month to months_ahead months later (J13 keeps them ahead).
-- Security definer so the jobs role can add partitions without DDL rights; partitions stay owned by the owner.
create function audit.ensure_partitions(months_ahead int) returns void language plpgsql
    security definer set search_path = pg_catalog, public as $$
declare
    m date := date_trunc('month', now() at time zone 'UTC')::date;
    name text;
begin
    for i in 0..months_ahead loop
        name := 'audit_event_' || to_char(m + make_interval(months => i), 'YYYY_MM');
        if to_regclass('audit.' || name) is null then
            execute format(
                'create table audit.%I partition of audit.audit_event for values from (%L) to (%L)',
                name,
                (m + make_interval(months => i))::timestamp at time zone 'UTC',
                (m + make_interval(months => i + 1))::timestamp at time zone 'UTC');
        end if;
    end loop;
end $$;
select audit.ensure_partitions(3);

-- Shared immutability trigger for ledger, version, audit and posted financial tables (SDS 03 §1).
-- Applies to the owner too unless the trigger is explicitly disabled (NFR-AUD-01).
create function public.forbid_update_delete() returns trigger language plpgsql as $$
begin
    raise exception '% on %.% is not allowed: the table is insert-only', tg_op, tg_table_schema, tg_table_name
        using errcode = '42501';
end $$;
create trigger trg_audit_event_forbid_update_delete before update or delete on audit.audit_event
    for each row execute function public.forbid_update_delete();

create table audit.audit_seal (
    id              bigserial primary key,
    seqs            bigint[]    not null,
    batch_hash      text        not null,
    prev_chain_hash text        not null,
    chain_hash      text        not null,
    sealed_at       timestamptz not null
);
create index ix_audit_seal_seqs on audit.audit_seal using gin (seqs);
create trigger trg_audit_seal_forbid_update_delete before update or delete on audit.audit_seal
    for each row execute function public.forbid_update_delete();

-- Canonical text of one row: jsonb renders keys in a fixed order; instants as epoch microseconds so the
-- session time zone cannot change the hash.
create function audit.canonical(e audit.audit_event) returns text language sql stable as $$
    select jsonb_build_object(
        'seq', e.seq, 'occurredAt', (extract(epoch from e.occurred_at) * 1000000)::bigint, 'id', e.id,
        'orgId', e.org_id, 'actorUserId', e.actor_user_id, 'actorContext', e.actor_context,
        'breakGlassGrantId', e.break_glass_grant_id, 'action', e.action, 'targetType', e.target_type,
        'targetId', e.target_id, 'petId', e.pet_id, 'outcome', e.outcome, 'reason', e.reason,
        'changeSummary', e.change_summary, 'requestId', e.request_id, 'ipHash', e.ip_hash)::text
$$;

create function audit.batch_hash(p_seqs bigint[]) returns text language sql stable as $$
    select encode(sha256(convert_to(coalesce(string_agg(audit.canonical(e), E'\n' order by e.seq), ''), 'UTF8')), 'hex')
    from audit.audit_event e where e.seq = any(p_seqs)
$$;

-- J10: seal every unsealed row whose transaction can no longer be in flight, as one batch.
-- Rows of transactions still running (even with a lower seq) wait for a later batch.
create function audit.seal_pending() returns bigint language plpgsql as $$
declare
    v_seqs  bigint[];
    v_batch text;
    v_prev  text;
    v_id    bigint;
begin
    perform pg_advisory_xact_lock(hashtextextended('audit.seal_pending', 0));
    select array_agg(e.seq order by e.seq) into v_seqs
    from audit.audit_event e
    where e.xact_id < pg_snapshot_xmin(pg_current_snapshot())
      and not exists (select 1 from audit.audit_seal s where s.seqs @> array[e.seq]);
    if v_seqs is null then
        return null;
    end if;
    v_batch := audit.batch_hash(v_seqs);
    select chain_hash into v_prev from audit.audit_seal order by id desc limit 1;
    v_prev := coalesce(v_prev, repeat('0', 64));
    insert into audit.audit_seal (seqs, batch_hash, prev_chain_hash, chain_hash, sealed_at)
    values (v_seqs, v_batch, v_prev, encode(sha256(convert_to(v_prev || v_batch, 'UTF8')), 'hex'), now())
    returning id into v_id;
    return v_id;
end $$;

-- Chain verifier: id of the first seal whose rows or links no longer match, or null when intact.
create function audit.verify_chain() returns bigint language plpgsql stable as $$
declare
    s      record;
    v_prev text := repeat('0', 64);
begin
    for s in select * from audit.audit_seal order by id loop
        if s.prev_chain_hash <> v_prev
           or s.batch_hash <> audit.batch_hash(s.seqs)
           or s.chain_hash <> encode(sha256(convert_to(s.prev_chain_hash || s.batch_hash, 'UTF8')), 'hex') then
            return s.id;
        end if;
        v_prev := s.chain_hash;
    end loop;
    return null;
end $$;

grant usage on schema audit to phsms_app, phsms_jobs;
-- The app role appends only; tenant-scoped reads come with the audit query API (NFR-AUD-03, PHS-29).
grant insert on audit.audit_event to phsms_app;
grant usage on sequence audit.audit_event_seq_seq to phsms_app;
grant select on audit.audit_event to phsms_jobs;
grant select, insert on audit.audit_seal to phsms_jobs;
grant usage on sequence audit.audit_seal_id_seq to phsms_jobs;
grant execute on function audit.seal_pending(), audit.verify_chain(), audit.ensure_partitions(int) to phsms_jobs;
revoke execute on function audit.seal_pending(), audit.verify_chain(), audit.ensure_partitions(int) from public;
