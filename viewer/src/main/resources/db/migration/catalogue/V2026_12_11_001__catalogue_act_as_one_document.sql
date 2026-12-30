-- SPDX-License-Identifier: MIT
-- An act is one aggregate, read and written whole, so it is one row with one document. It is a new
-- table, not a column of act: a pod of the release that runs while this one deploys then never sees
-- an act without its versions. A change that such a pod records is found again by the next scan,
-- if the deploy takes less time than the overlap of the scan (viewer.catalogue.changes.overlap,
-- 30 minutes).
-- Add catalogued_act to R__catalogue_emptied.sql the next time that script is changed to empty the
-- catalogue. To change it now would empty the catalogue on this release.
create table catalogued_act (
  celex act_identifier primary key,
  eli text unique,
  version_celexes text[] not null,
  document jsonb not null, -- noqa: RF04
  missing jsonb not null default '{}',
  checked_at timestamptz not null,
  modified timestamptz,
  first_seen timestamptz,
  due_at timestamptz,
  read_at timestamptz,
  check ((first_seen is null) = (due_at is null))
);
create index catalogued_act_version_celexes on catalogued_act using gin (version_celexes);
create index catalogued_act_due_at on catalogued_act (due_at) where due_at is not null;

comment on table catalogued_act is
'An act by its CELEX, as Cellar has it (Acts): read from Cellar on its first read and kept, with the refresh that waits for it.';
comment on column catalogued_act.celex is
'The CELEX of the act.';
comment on column catalogued_act.eli is
'The ELI path of the act, where it has one.';
comment on column catalogued_act.version_celexes is
'The CELEX of each version in the document, to find an act by a version.';
comment on column catalogued_act.document is
'The whole act with its versions, dates, titles, amendments and publications (ActJson).';
comment on column catalogued_act.missing is
'Each version that Cellar no longer lists: its CELEX, to when a read first did not list it.';
comment on column catalogued_act.checked_at is
'When Cellar was last asked about the act. The epoch makes the viewer read it again on its next visit.';
comment on column catalogued_act.modified is
'The latest date of a change that is waiting to be read. Null when nothing is waiting.';
comment on column catalogued_act.first_seen is
'When the scan first saw the waiting change. Null when nothing is waiting.';
comment on column catalogued_act.due_at is
'When the act is to be read again. Null when nothing is waiting.';
comment on column catalogued_act.read_at is
'When the act was last sent to be read again. Null if never.';

-- The document is the JSON of ActJson.
insert into
  catalogued_act (
    celex,
    eli,
    version_celexes,
    document,
    missing,
    checked_at,
    modified,
    first_seen,
    due_at,
    read_at
  )
select
  a.celex,
  a.eli,
  v.celexes,
  jsonb_build_object(
    'celex', a.celex,
    'eli', a.eli,
    'type', a.resource_type,
    'titles', coalesce((
      select jsonb_object_agg(t.language_code, t.title) from act_title as t
      where t.act = a.celex
    ), '{}'),
    'dateOfDocument', a.date_of_document,
    'inForce', a.in_force,
    'endOfValidity', a.end_of_validity,
    'repealedBy', a.repealed_by,
    'versions', v.documents,
    'dates', coalesce((
      select
        jsonb_agg(jsonb_build_object(
          'date', d.falls_on,
          'kind', d.kind,
          'forPart', d.for_part,
          'provisional', d.provisional,
          'source', d.source,
          'clause', jsonb_build_object(
            'from', d.anchor,
            'days', d.days_after,
            'provisions', d.provisions,
            'amendedBy', d.amended_by,
            'setBy', d.set_by,
            'text', d.remark
          )
        ) order by d.ordinal)
      from act_date as d
      where d.act = a.celex and d.subject = a.celex
    ), '[]'),
    'amendingDates', coalesce((
      select jsonb_object_agg(s.subject, s.dates)
      from (
        select
          d.subject,
          jsonb_agg(jsonb_build_object(
            'date', d.falls_on,
            'kind', d.kind,
            'forPart', d.for_part,
            'provisional', d.provisional,
            'source', d.source,
            'clause', jsonb_build_object(
              'from', d.anchor,
              'days', d.days_after,
              'provisions', d.provisions,
              'amendedBy', d.amended_by,
              'setBy', d.set_by,
              'text', d.remark
            )
          ) order by d.ordinal) as dates
        from act_date as d
        where d.act = a.celex and d.subject <> a.celex
        group by d.subject
      ) as s
    ), '{}'),
    'amendments', coalesce((
      select
        jsonb_agg(jsonb_build_object(
          'act', m.amending,
          'location', m.cellar_location,
          'place', m.place,
          'role', m.kind,
          'from', m.valid_from,
          'until', m.valid_until,
          'languages', m.languages
        ) order by m.ordinal)
      from act_amendment as m
      where m.act = a.celex
    ), '[]'),
    'publications', coalesce((
      select
        jsonb_object_agg(p.subject, jsonb_build_object(
          'eli', p.eli,
          'titles', coalesce((
            select jsonb_object_agg(t.language_code, t.title)
            from act_publication_title as t
            where t.act = p.act and t.subject = p.subject
          ), '{}'),
          'journal', case
            when p.series is not null and p.published is not null
              then jsonb_build_object(
                'series', p.series,
                'number', p.number,
                'issue', p.issue,
                'published', p.published
              )
          end
        ))
      from act_publication as p
      where p.act = a.celex
    ), '{}')
  ) as document, -- noqa: RF04
  v.missing,
  a.checked_at,
  c.modified,
  c.first_seen,
  c.due_at,
  c.read_at
from act as a
cross join
  lateral (
    select
      coalesce(array_agg(
        e.celex order by e.starts_on, e.kind <> 'ORIGINAL', e.celex
      ), '{}') as celexes,
      coalesce(jsonb_agg(jsonb_build_object(
        'kind', e.kind,
        'date', e.starts_on,
        'celex', e.celex,
        'interim', e.interim,
        'integrates', e.integrates,
        'languages', e.languages,
        'formex', coalesce((
          select
            jsonb_object_agg(
              f.language_code, jsonb_build_object('fixity', f.fixity, 'modified', f.modified)
            )
          from version_formex as f
          where f.act = e.act and f.celex = e.celex
        ), '{}')
      ) order by e.starts_on, e.kind <> 'ORIGINAL', e.celex), '[]') as documents,
      coalesce(
        jsonb_object_agg(e.celex, e.missing_since) filter (where e.missing_since is not null), '{}'
      ) as missing
    from version as e
    where e.act = a.celex
  ) as v
left join act_change as c on a.celex = c.act
on conflict do nothing;

-- New acts are only in catalogued_act, so these rows can no longer refer to act and version.
do $$
declare
  key record;
begin
  for key in
    select conrelid::regclass as referring, conname
    from pg_constraint
    where
      contype = 'f'
      and conrelid in (
        'preparation'::regclass, 'preparation_entry'::regclass, 'text_progress'::regclass
      )
      and confrelid in ('act'::regclass, 'version'::regclass)
  loop
    execute format('alter table %s drop constraint %I', key.referring, key.conname);
  end loop;
end
$$;

comment on table act is
'deprecated: catalogued_act holds this. Dropped in a later release.';
comment on table act_title is
'deprecated: catalogued_act holds this. Dropped in a later release.';
comment on table act_date is
'deprecated: catalogued_act holds this. Dropped in a later release.';
comment on table act_amendment is
'deprecated: catalogued_act holds this. Dropped in a later release.';
comment on table act_publication is
'deprecated: catalogued_act holds this. Dropped in a later release.';
comment on table act_publication_title is
'deprecated: catalogued_act holds this. Dropped in a later release.';
comment on table version is
'deprecated: catalogued_act holds this. Dropped in a later release.';
comment on table version_formex is
'deprecated: catalogued_act holds this. Dropped in a later release.';
comment on table act_change is
'deprecated: catalogued_act holds this. Dropped in a later release.';
