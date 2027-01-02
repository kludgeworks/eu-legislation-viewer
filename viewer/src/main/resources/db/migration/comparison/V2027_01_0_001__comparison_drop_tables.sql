-- SPDX-License-Identifier: MIT
-- Contract: drops the comparison tables that v2026.12.11 deprecated: the comparisons are kept in
-- Valkey. v2026.12.11, which runs while this release deploys, does not read or write them.
drop table text_comparison_whole, text_comparison;
