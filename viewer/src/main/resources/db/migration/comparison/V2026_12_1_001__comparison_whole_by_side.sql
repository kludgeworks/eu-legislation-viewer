-- SPDX-License-Identifier: MIT
-- A difference is known by its side and its eId (DifferenceId), not by its eId alone: the later
-- text can keep a deleted occurrence and have a live occurrence with the same eId. Each row kept
-- before is of an annex inserted whole (Difference.kept cuts down no other difference), so it is
-- not deleted: the default false is correct for it. The default stays, for the release that runs
-- while this one deploys, which does not write the column.
alter table text_comparison_whole
add column deleted boolean not null default false;

alter table text_comparison_whole drop constraint text_comparison_whole_pkey;
alter table text_comparison_whole add primary key (from_text, to_text, deleted, e_id);

comment on column text_comparison_whole.deleted is
'Whether the difference is a deleted occurrence, at e_id in the earlier text. Otherwise it is at e_id in the later text.';
comment on table text_comparison_whole is
'The whole occurrence of each difference that is cut down in a comparison, by its side (deleted) and its eId, read only when the reader opens a fold.';
