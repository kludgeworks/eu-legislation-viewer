-- SPDX-License-Identifier: MIT
-- A job failed as NO_FORMEX when Cellar gave no Formex file of a text that it lists with Formex.
-- That is Cellar not answering, so another attempt may help: such a job is UNAVAILABLE.
update ingest_job set failure = 'UNAVAILABLE'
where failure = 'NO_FORMEX';
