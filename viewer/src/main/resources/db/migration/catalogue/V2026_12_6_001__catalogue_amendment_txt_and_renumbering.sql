-- SPDX-License-Identifier: MIT
-- Cellar's type TXT, and no type at a location with DEVIENT (a renumbering), are now an amendment
-- (Amendment.Role.AMENDMENT). An act read before this release has OTHER for these amendments. The
-- table does not keep Cellar's type, so a row of OTHER cannot be corrected here.
--
-- Read again, an hour from now, each held act that has an amendment of OTHER, when the release that
-- runs while this one deploys has stopped. Not earlier, also for an act that is due already: the
-- old release would read it with the old reading, and the act would not be read again. An act due
-- later keeps its time.
insert into act_change (act, first_seen, due_at)
select distinct
  act,
  now() as first_seen,
  now() + interval '1 hour' as due_at
from act_amendment
where kind = 'OTHER'
on conflict (act) do update set
  first_seen = coalesce(act_change.first_seen, excluded.first_seen),
  due_at = greatest(act_change.due_at, excluded.due_at);
