-- Spring Modulith's event registry: a row per listener of a published domain event, written in the transaction that
-- publishes it and deleted once the listener succeeded. Rows left by a failure are published again on the next start.
-- The columns and indexes are those of Modulith 2.2 (schemas/v2/schema-postgresql.sql).
create schema events;

create table events.event_publication (
    id                     uuid        primary key,
    listener_id            text        not null,
    event_type             text        not null,
    serialized_event       text        not null,
    publication_date       timestamptz not null,
    completion_date        timestamptz,
    status                 text,
    completion_attempts    integer,
    last_resubmission_date timestamptz
);

create index event_publication_serialized_event_hash_idx on events.event_publication using hash (serialized_event);
create index event_publication_by_completion_date_idx on events.event_publication (completion_date);

grant usage on schema events to phsms_app;
grant select, insert, update, delete on events.event_publication to phsms_app;
