<!-- SPDX-License-Identifier: MIT -->

# Brief: the history of a deleted provision and of the title

Agreed on 6 December 2026, after a design interview. It is the last part of B1 of ISS-297.

## 1. Reader task

See which acts changed one provision (Read: the history of a provision).

## 2. Behaviour

A deleted provision:

1. The reader opens `/eli/reg_impl/2018/2019/2025-06-23/eng`. Between Article 1 and Article 3, the
   text has the block of the deleted Article 2, with the ▼ tag of 2019/2072. The block does not
   change.
2. The reader operates the ▼ tag. The history opens below the block: "History of Article 2 · 1
   amending act changed it", and the line "2019/2072 repealed it. Applied from 14 December 2019 ·
   Article 18 of 2019/2072. See this change".
3. A deleted provision in a provision opens its own history, not the history of the provision
   around it. Example: the deleted point (b) of Article 4(1) of 767/2008.
4. Where a number is the number of a deleted provision and of a live provision, each opens its own
   history. Example: point 6.1.3 of the annex of 2015/1998. The deleted point shows 2019/103, and
   the live point shows 2022/1174.
5. Where Cellar has a record only at the provision that holds the deleted provision, the line has
   the verb of the tag and the date of that record: "810/2009 deleted it. Applied from 5 April
   2010", with the clause. If Cellar gives more than one day for the act, the line has no day.
6. Where one kept deletion holds more than one deleted provision, its ▼ tag opens one history for
   each of them, in the order of the text. Example: points 6.8.1.6 to 6.8.1.9 of the annex of
   2015/1998.

The title:

7. The title has the ▼ tag where the text has a tag at the title. Where the title has a history
   and no tag, it has the hollow sign ▽. Example: the title of Directive 2013/36 has ▽.
8. The sign opens "History of the title" below the title, with the line "2019/2034 replaced it."
   The line has no day: 2019/2034 is a directive with more than one day, and the data does not
   say which day is for this change.

The other pages:

9. The page of an amending act does not change.
10. The outline does not change: it does not list a kept deletion.
11. The API gives the same histories as the page.

## 3. Visual direction

- The history box, the ▼ tag and the ▽ sign are in the layer of the words of the viewer. They are
  the elements that exist. There is no new colour variable.
- The block of a deleted provision stays as it is. It gets no words.

## 4. Loading states

- Ready: as in Behaviour.
- Arriving: the history box loads as the history of a provision does now.
- Empty: a title without a tag and without a record has no sign.
- Preparing, missing, failed: no change.

## 5. Acceptance criteria

1. On `/eli/reg_impl/2018/2019/2025-06-23/eng`, the ▼ tag of the deleted Article 2 opens "History
   of Article 2" with 2019/2072, "repealed", 14 December 2019. The tag of the deleted Annex II
   does the same for Annex II.
2. On `/eli/reg_impl/2015/1998/2026-03-22/eng`, the deleted point 6.1.3 shows 2019/103 and not
   2022/1174. The live point 6.1.3 shows 2022/1174 and not 2019/103.
3. On `/eli/reg/2008/767/2026-11-17/eng`, the deleted point (b) of Article 4(1) shows "810/2009
   deleted it", with 5 April 2010.
4. On a text of Directive 2013/36 from 25 December 2019, for example
   `/eli/dir/2013/36/2026-01-11/eng`, the title has ▽. It opens "History of the title" with
   "2019/2034 replaced it." and no day.
5. On `/eli/reg/2016/679/2017-01-01/eng`, the title has no sign.
6. The page of 2019/2072 for 2018/2019, `/eli/reg_impl/2018/2019/eng/history/32019R2072`, is the
   same as before.
7. The outline of 2018/2019 does not list Article 2 or Annex II.
8. The API gives the lines of criteria 1 to 4 with the same acts, verbs and dates.
9. Each history opens and closes with the keyboard.

## 6. Assumptions

- The law (decided by the owner, 4 and 5 December 2026):
  - A tag has one meaning, the meaning of the comparison.
  - A complete deleted provision that the text keeps is of the act that deleted it.
  - Cellar's record at a number that the text uses two times goes to the deleted provision, if its
    act deleted that provision.
- New, for the Business rules catalogue: the history of a deleted provision with no record of its
  own takes the verb from its tag and the date from Cellar's record at the provision that holds
  it. The title of the act has a history, from Cellar's records at the title and from its tags.
  The rule is `the-history-of-a-provision`, with a new revision.
- Not decided, because no real example was found: a title with a tag and no Cellar record. The
  builder stops and asks the owner if a recorded act shows it.
- Not verified: if Cellar has a record for Attachment 6-D of 2015/1998, deleted by 2022/1174.
- The builder decides the address of the two histories. The address of a deleted provision has
  `deleted/` before the eId, as the address of a deleted difference does.
- The builder decides the form of the history in the API.

## 7. Changes to docs/design.md

- The term "history of a provision": the title of the act and a deleted provision that the text
  keeps have a history also. The ▼ tag of a deleted provision opens the history of that provision.
- The term "kept deletion": its ▼ tag opens the history of the deleted provision.
- The review scenarios: add "Read, the history of a deleted provision",
  `/eli/reg_impl/2018/2019/2025-06-23/eng`, and "Read, the history of the title",
  `/eli/dir/2013/36/2026-01-11/eng`.
