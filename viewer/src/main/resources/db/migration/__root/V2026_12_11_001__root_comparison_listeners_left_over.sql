-- SPDX-License-Identifier: MIT
-- The comparisons are kept in Valkey, so ComparisonKept and the listeners ComparisonCleanup and
-- KeptComparisonCheck are gone. A publication of them that is not completed would wait forever,
-- so it is deleted. Old pods add such rows while a rolling deploy runs, so the next release needs
-- this migration again.
delete from event_publication
where
  listener_id like '%.comparison.application.ComparisonCleanup.%'
  or listener_id like '%.comparison.application.KeptComparisonCheck.%'
  or event_type like '%.comparison.ComparisonKept';
