-- SPDX-License-Identifier: MIT
-- Deletes again what V2026_12_11_001__root_comparison_listeners_left_over deleted: the publications
-- of ComparisonKept and of its listeners ComparisonCleanup and KeptComparisonCheck. Pods of
-- v2026.12.10 could add them while v2026.12.11 deployed. Neither v2026.12.11 nor this release has
-- the event or its listeners, so a publication of them would wait forever.
delete from event_publication
where
  listener_id like '%.comparison.application.ComparisonCleanup.%'
  or listener_id like '%.comparison.application.KeptComparisonCheck.%'
  or event_type like '%.comparison.ComparisonKept';
