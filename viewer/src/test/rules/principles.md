<!-- SPDX-License-Identifier: MIT -->

# The principles of the business rules

The rules of two or more features follow each principle on this page. The list of a principle
gives these rules, and their examples prove it.

## Where a change shows, and the history it is in

A change shows one time, at the provision where the act made it. A change is in the history of each
provision that has words from it. When an act replaces or inserts a provision, each provision in it
has words from that act.

- `places`: [`a-place-is-the-occurrences-it-names`](catalogue/places.feature),
  [`a-place-the-text-does-not-have`](catalogue/places.feature)
- `the-history-of-an-act`:
  [`the-changes-of-an-amending-act`](catalogue/the-history-of-an-act.feature),
  [`the-occurrences-of-a-change`](catalogue/the-history-of-an-act.feature),
  [`the-history-of-a-provision`](catalogue/the-history-of-an-act.feature),
  [`the-history-of-a-deleted-provision`](catalogue/the-history-of-an-act.feature),
  [`the-days-of-a-change-of-a-provision`](catalogue/the-history-of-an-act.feature)
- `the-text-a-comparison-shows`:
  [`changes-that-do-not-apply-yet`](catalogue/the-text-a-comparison-shows.feature)
- `the-text-and-the-law-on-a-day`:
  [`the-version-date-of-a-change`](catalogue/the-text-and-the-law-on-a-day.feature)
- `what-counts-as-a-difference`:
  [`one-difference-for-each-occurrence`](comparison/what-counts-as-a-difference.feature),
  [`same-acts-one-difference`](comparison/what-counts-as-a-difference.feature)
- `the-changes-of-one-act`:
  [`chapter-the-annex-keeps-flat`](comparison/the-changes-of-one-act.feature),
  [`differences-at-a-place`](comparison/the-changes-of-one-act.feature)
- `neighbours`: [`last-change-of-a-neighbour`](comparison/neighbours.feature)
- `who-made-a-change`: [`who-deleted-an-occurrence`](comparison/who-made-a-change.feature),
  [`amendments-around-and-in-an-occurrence`](comparison/who-made-a-change.feature),
  [`the-line-of-an-occurrence`](comparison/who-made-a-change.feature),
  [`act-changes-only-what-the-law-has`](comparison/who-made-a-change.feature)
- `the-tags-of-a-text`: [`tags-of-an-occurrence`](content/the-tags-of-a-text.feature)

## The tags and Cellar name the acts

The history of an act and the acts of a version use the tags of a text and the amendments in Cellar
together. For each text, the sidenote uses the tags, else Cellar.

- The two sources together:
  - `the-history-of-an-act`:
    [`the-history-of-a-provision`](catalogue/the-history-of-an-act.feature),
    [`the-history-of-a-deleted-provision`](catalogue/the-history-of-an-act.feature),
    [`the-history-of-the-title`](catalogue/the-history-of-an-act.feature)
  - `what-a-comparison-covers`:
    [`the-acts-a-version-includes`](catalogue/what-a-comparison-covers.feature)
- For each text, the tags, else Cellar. For a cell or a row, Cellar gives only the acts of which
  one made the change, and names no act:
  - `who-made-a-change`: [`tags-else-cellar`](comparison/who-made-a-change.feature),
    [`tags-name-the-acts-of-a-cell`](comparison/who-made-a-change.feature),
    [`tagged-act-was-last`](comparison/who-made-a-change.feature)

## A corrigendum corrects

A corrigendum corrects its act from the start. It is not an amending act.

- `the-history-of-an-act`: [`the-amending-acts-of-an-act`](catalogue/the-history-of-an-act.feature),
  [`the-corrigenda-of-an-act`](catalogue/the-history-of-an-act.feature),
  [`the-amending-acts-between-two-days`](catalogue/the-history-of-an-act.feature)
- `what-a-comparison-covers`:
  [`the-acts-between-two-versions`](catalogue/what-a-comparison-covers.feature)
- `neighbours`: [`last-change-of-a-neighbour`](comparison/neighbours.feature)
- `when-a-change-applies`:
  [`corrigendum-corrects-from-the-start`](comparison/when-a-change-applies.feature)
- `who-made-a-change`: [`corrigendum-corrects`](comparison/who-made-a-change.feature)

## A change gets its days from Cellar

A change gets its days from Cellar: from the dates of its act and from the day at the place of the
change. It does not get them from the text that first has the change.

- `the-history-of-an-act`: [`the-days-of-change`](catalogue/the-history-of-an-act.feature),
  [`the-parts-of-an-amending-act`](catalogue/the-history-of-an-act.feature),
  [`the-days-of-a-change-of-a-provision`](catalogue/the-history-of-an-act.feature)
- `when-an-act-applies`:
  [`a-corrected-date-moves-its-amendments`](catalogue/when-an-act-applies.feature),
  [`date-from-the-act`](catalogue/when-an-act-applies.feature)
- `neighbours`: [`last-change-of-a-neighbour`](comparison/neighbours.feature)
- `when-a-change-applies`: [`a-stale-day-of-cellar`](comparison/when-a-change-applies.feature),
  [`the-clause-of-the-date`](comparison/when-a-change-applies.feature),
  [`corrigendum-corrects-from-the-start`](comparison/when-a-change-applies.feature),
  [`the-days-of-a-part`](comparison/when-a-change-applies.feature)
- `who-made-a-change`: [`act-named-for-a-part`](comparison/who-made-a-change.feature)

## Entry into force and application

Entry into force and application are two facts. An act applies only from a day that is one of its
dates.

- `the-state-on-a-day`: [`does-not-apply-yet`](catalogue/the-state-on-a-day.feature),
  [`one-more-day`](catalogue/the-state-on-a-day.feature),
  [`the-earliest-entry-into-force`](catalogue/the-state-on-a-day.feature),
  [`the-first-and-the-last-day`](catalogue/the-state-on-a-day.feature),
  [`the-day-of-provisional-application`](catalogue/the-state-on-a-day.feature),
  [`provisional-in-part`](catalogue/the-state-on-a-day.feature)
- `the-text-and-the-law-on-a-day`:
  [`a-place-date-the-act-can-apply-from`](catalogue/the-text-and-the-law-on-a-day.feature)
- `the-versions-of-an-act`:
  [`the-original-text-of-an-act`](catalogue/the-versions-of-an-act.feature),
  [`the-dates-the-original-text-shows`](catalogue/the-versions-of-an-act.feature)
- `when-an-act-applies`: [`an-end-for-a-part`](catalogue/when-an-act-applies.feature),
  [`whole-act-applies-from`](catalogue/when-an-act-applies.feature),
  [`date-for-a-part`](catalogue/when-an-act-applies.feature),
  [`a-day-the-act-can-apply-from`](catalogue/when-an-act-applies.feature)

## The acts between the two texts

A comparison covers only the acts, and the parts of acts, between its two texts.

- `the-history-of-an-act`:
  [`the-amending-acts-between-two-days`](catalogue/the-history-of-an-act.feature),
  [`cellars-amendments-that-count`](catalogue/the-history-of-an-act.feature)
- `what-a-comparison-covers`:
  [`the-acts-between-two-versions`](catalogue/what-a-comparison-covers.feature),
  [`one-act-between-the-versions`](catalogue/what-a-comparison-covers.feature)
- `when-a-change-applies`: [`the-days-of-a-part`](comparison/when-a-change-applies.feature)
- `who-made-a-change`: [`only-acts-between-the-texts`](comparison/who-made-a-change.feature),
  [`act-named-for-a-part`](comparison/who-made-a-change.feature)

## The language of the reader

An act or a change that changes the text only in other languages does not count for the reader. If
no version of the act is in the language of the reader, all its versions give its amending acts and
corrigenda.

- `the-history-of-an-act`: [`the-amending-acts-of-an-act`](catalogue/the-history-of-an-act.feature),
  [`the-changes-of-an-amending-act`](catalogue/the-history-of-an-act.feature),
  [`the-corrigenda-of-an-act`](catalogue/the-history-of-an-act.feature),
  [`cellars-amendments-that-count`](catalogue/the-history-of-an-act.feature)
- `the-text-and-the-law-on-a-day`:
  [`the-acts-that-made-a-text-in-the-language`](catalogue/the-text-and-the-law-on-a-day.feature),
  [`the-acts-that-can-make-a-divergence`](catalogue/the-text-and-the-law-on-a-day.feature)

## One version, unchanged

Each text that a page shows is one version of the act, unchanged.

- `the-text-a-comparison-shows`:
  [`the-text-for-a-day`](catalogue/the-text-a-comparison-shows.feature)
- `the-text-and-the-law-on-a-day`:
  [`the-text-of-a-day-is-a-version`](catalogue/the-text-and-the-law-on-a-day.feature)
- `what-a-comparison-covers`:
  [`a-comparison-is-of-two-versions`](catalogue/what-a-comparison-covers.feature),
  [`one-version-a-day-in-each-language`](catalogue/what-a-comparison-covers.feature)

## Where the text is not the law

A text is not the law where a change in it does not apply yet. It is also not the law where a change
that applies is not in it, and in the deferred application of the act.

- `the-text-a-comparison-shows`:
  [`changes-that-do-not-apply-yet`](catalogue/the-text-a-comparison-shows.feature)
- `the-text-and-the-law-on-a-day`:
  [`the-text-agrees-with-the-law`](catalogue/the-text-and-the-law-on-a-day.feature),
  [`pending-amendment`](catalogue/the-text-and-the-law-on-a-day.feature),
  [`prospective-amendment`](catalogue/the-text-and-the-law-on-a-day.feature),
  [`deferred-application-of-the-act`](catalogue/the-text-and-the-law-on-a-day.feature),
  [`undated-pending-amendment`](catalogue/the-text-and-the-law-on-a-day.feature),
  [`where-the-text-of-a-day-is-not-the-law`](catalogue/the-text-and-the-law-on-a-day.feature)

## Each part pairs with what it was

A comparison pairs a part of the later text with what it was in the earlier text, and then compares
the two. A part that pairs with no part shows as inserted or deleted.

- `how-two-texts-pair`: [`siblings-pair-by-place`](comparison/how-two-texts-pair.feature),
  [`kept-deletion-pairs-first`](comparison/how-two-texts-pair.feature),
  [`renumbered-occurrence`](comparison/how-two-texts-pair.feature),
  [`moved-occurrence`](comparison/how-two-texts-pair.feature),
  [`level-merged-into-the-one-before`](comparison/how-two-texts-pair.feature),
  [`blocks-pair-with-what-they-were`](comparison/how-two-texts-pair.feature),
  [`table-row-by-row`](comparison/how-two-texts-pair.feature),
  [`local-number-refers-to-its-provision`](comparison/how-two-texts-pair.feature),
  [`unnumbered-occurrence-moves-by-its-eid`](comparison/how-two-texts-pair.feature)
- `what-counts-as-a-difference`:
  [`footnotes-belong-to-their-occurrence`](comparison/what-counts-as-a-difference.feature)
- `who-made-a-change`: [`the-same-cell-in-each-text`](comparison/who-made-a-change.feature)

## The codes of Cellar

Cellar gives its dates and its amendments codes. A code tells the type of a date, what sets the
date, or what the amendment does to the text.

- `the-history-of-an-act`:
  [`an-unknown-type-changes-no-words`](catalogue/the-history-of-an-act.feature)
- `when-an-act-applies`: [`the-type-of-a-date`](catalogue/when-an-act-applies.feature),
  [`what-sets-a-date`](catalogue/when-an-act-applies.feature),
  [`a-day-the-member-states-apply-a-directive`](catalogue/when-an-act-applies.feature)
- `who-made-a-change`: [`modification-from-cellar`](comparison/who-made-a-change.feature)

## No guess

Where the data does not tell a fact, the viewer does not guess it.

- `the-history-of-an-act`:
  [`the-other-acts-of-its-version`](catalogue/the-history-of-an-act.feature)
- `the-state-on-a-day`: [`not-known`](catalogue/the-state-on-a-day.feature),
  [`provisional-in-part`](catalogue/the-state-on-a-day.feature)
- `the-text-and-the-law-on-a-day`:
  [`undated-pending-amendment`](catalogue/the-text-and-the-law-on-a-day.feature)
- `when-an-act-applies`: [`a-placeholder-is-no-day`](catalogue/when-an-act-applies.feature),
  [`a-date-checked-against-the-text`](catalogue/when-an-act-applies.feature)
- `when-a-change-applies`: [`the-clause-of-the-date`](comparison/when-a-change-applies.feature)
- `who-made-a-change`: [`no-act-named`](comparison/who-made-a-change.feature),
  [`first-text-with-the-change`](comparison/who-made-a-change.feature),
  [`modification-without-an-act`](comparison/who-made-a-change.feature),
  [`the-acts-before-the-first-text`](comparison/who-made-a-change.feature)
