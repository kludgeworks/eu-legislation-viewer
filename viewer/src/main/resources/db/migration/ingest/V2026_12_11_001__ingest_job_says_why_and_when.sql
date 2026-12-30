-- SPDX-License-Identifier: MIT
-- Expand: a job says why it was asked for, and when. Old pods still insert rows without these
-- columns, so each has a default.
alter table ingest_job
add column reason text not null default 'NEEDED'
check (reason in ('NEEDED', 'ADDED', 'RETRIED', 'REPUBLISHED')),
add column requested_at timestamptz not null default now();
update ingest_job set requested_at = created_at;

comment on column ingest_job.reason is
'Why the job was last queued (Reason): NEEDED, ADDED (Cellar added the version or the language, and no reader asked), RETRIED or REPUBLISHED.';
comment on column ingest_job.requested_at is
'When the job was last queued. Jobs of one request share it.';
