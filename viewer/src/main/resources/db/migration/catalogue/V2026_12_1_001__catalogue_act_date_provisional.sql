-- SPDX-License-Identifier: MIT
-- Whether an act applies provisionally from a date, before it enters into force
-- (ActDate.provisional). Cellar's code is MA/PROV, which the viewer read before as a date for a
-- part.
alter table act_date
add column provisional boolean not null default false;

comment on column act_date.provisional is
'Whether the act applies provisionally from act_date.falls_on, before it enters into force: '
'Cellar''s MA/PROV, for example of an international agreement.';

-- Read every held act again, an hour from now, when the release that runs while this one deploys
-- has stopped: an act read before this release has its dates of provisional application as dates
-- for a part. Not earlier, also for an act that is due already: the old release would read it with
-- the old reading, and the act would not be read again. An act due later keeps its time.
insert into act_change (act, first_seen, due_at)
select
  celex as act,
  now() as first_seen,
  now() + interval '1 hour' as due_at
from act
on conflict (act) do update set
  first_seen = coalesce(act_change.first_seen, excluded.first_seen),
  due_at = greatest(act_change.due_at, excluded.due_at);
