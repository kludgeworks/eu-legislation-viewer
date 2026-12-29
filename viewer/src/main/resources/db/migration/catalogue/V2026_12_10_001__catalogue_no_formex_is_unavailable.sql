-- SPDX-License-Identifier: MIT
-- A text failed as NO_FORMEX when Cellar gave no Formex file of a text that it lists with Formex.
-- That is Cellar not answering, so another attempt may help: such a text is UNAVAILABLE.
update text_progress set failure = 'UNAVAILABLE'
where failure = 'NO_FORMEX';
