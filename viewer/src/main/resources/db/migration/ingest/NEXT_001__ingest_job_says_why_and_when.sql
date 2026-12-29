-- SPDX-License-Identifier: MIT
-- Expand: a job says why it was asked for, when, and in which trace it failed. Old pods still
-- insert rows without these columns, so each has a default or is nullable.
alter table ingest_job
add column reason text not null default 'NEEDED'
check (reason in ('NEEDED', 'ADDED', 'RETRIED', 'REPUBLISHED')),
add column requested_at timestamptz not null default now(),
add column failure_trace text;
update ingest_job set requested_at = created_at;

comment on column ingest_job.reason is
'Why the job was last queued (Reason): NEEDED, ADDED (Cellar added the version or the language, and no reader asked), RETRIED or REPUBLISHED.';
comment on column ingest_job.requested_at is
'When the job was last queued. Jobs of one request share it.';
comment on column ingest_job.failure_trace is
'The trace id of the attempt that failed the job, if tracing recorded one.';
