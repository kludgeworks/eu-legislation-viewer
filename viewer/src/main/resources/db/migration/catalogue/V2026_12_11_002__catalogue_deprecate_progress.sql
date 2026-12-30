-- SPDX-License-Identifier: MIT
-- The progress of a text is read from its ingest job. Old pods still write these tables.
comment on table text_progress is
'deprecated: ingest_job says how far each text is. To be dropped in the next release.';
comment on table preparation is
'deprecated: ingest_job says how far each text is. To be dropped in the next release.';
comment on table preparation_entry is
'deprecated: ingest_job says how far each text is. To be dropped in the next release.';
