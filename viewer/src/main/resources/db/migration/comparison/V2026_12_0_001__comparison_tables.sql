-- SPDX-License-Identifier: MIT
-- Compact per-table row and cell diff summaries alongside text_comparison.kept so multi-step
-- table attribution reads intermediate steps without deserializing the full comparison JSON.
alter table text_comparison add column tables bytea;
alter table text_comparison alter column tables set compression lz4;

comment on column text_comparison.tables is
'The differing tables of the comparison as JSON (OccurrenceTables), kept apart from kept for fast step attribution.';
