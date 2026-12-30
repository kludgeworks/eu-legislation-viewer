-- SPDX-License-Identifier: MIT
-- Comparisons are kept in Valkey. The tables stay while a rolling deploy has old pods.
comment on table text_comparison is 'deprecated: comparisons are kept in Valkey';
comment on table text_comparison_whole is 'deprecated: comparisons are kept in Valkey';
