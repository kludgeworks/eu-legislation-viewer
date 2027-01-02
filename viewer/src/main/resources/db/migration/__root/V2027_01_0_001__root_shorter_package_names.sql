-- SPDX-License-Identifier: MIT
-- The viewer's package dev.groknull.kludgeworks.eu.legislation.viewer is now dev.kludgeworks.eulaw.
-- The names of the modules and their classes did not change, so a publication that is not completed
-- yet keeps its event, under the new names of the class and of its listener. Old pods add such rows
-- while a rolling deploy runs, so the next release needs this migration again.
update event_publication
set
  event_type
  = replace(
    event_type, 'dev.groknull.kludgeworks.eu.legislation.viewer.', 'dev.kludgeworks.eulaw.'
  ),
  listener_id
  = replace(
    listener_id, 'dev.groknull.kludgeworks.eu.legislation.viewer.', 'dev.kludgeworks.eulaw.'
  )
where
  event_type like 'dev.groknull.kludgeworks.eu.legislation.viewer.%'
  or listener_id like '%dev.groknull.kludgeworks.eu.legislation.viewer.%';
