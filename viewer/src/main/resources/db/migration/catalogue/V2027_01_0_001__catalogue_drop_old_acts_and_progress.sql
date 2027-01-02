-- SPDX-License-Identifier: MIT
-- Contract: drops the tables that v2026.12.11 deprecated. v2026.12.11, which runs while this
-- release deploys, does not read or write them:
--   - the acts in tables of their own: catalogued_act holds each act as one document;
--   - the progress of each text: ingest_job says how far each text is.
drop table
text_progress,
preparation_entry,
preparation,
act_change,
version_formex,
version,
act_publication_title,
act_publication,
act_amendment,
act_date,
act_title,
act;
