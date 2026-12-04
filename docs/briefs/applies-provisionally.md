<!-- SPDX-License-Identifier: MIT -->

# Brief: the state "applies provisionally"

Agreed on 3 December 2026, after a design interview. The data is in PR #41
(`ActDate.provisional`, Cellar's `MA/PROV`).

## 1. Reader task

- Read the law as it was on a day (Read).
- See if the text of that day is the law on that day (Read: the status lines).

The example is the Interim Agreement on Trade with Mercosur, `22026A00184`. It applies
provisionally from 1 May 2026. Cellar does not give its entry into force.

## 2. Behaviour

1. The reader opens `/eli/agree_internation/2026/184/2026-06-01/eng`.
2. The status block shows one status line:

   > On 1 June 2026.
   > **22026A00184** applies provisionally. It is not in force yet, and its entry into force is
   > not known. It applies provisionally from 1 May 2026 · Article 23.3.2 of 22026A00184.
   > 22026X00868 set the day.

   The data does not tell the kind of the act that set the day, so the line does not call it a
   notice.

3. For a day in the past, the line uses the past tense: "applied provisionally", "It was not in
   force yet".
4. If Cellar gives the entry into force, and it is a later day, the second sentence says so: "It
   is not in force yet. It enters into force on {day}."
5. On a day before 1 May 2026 (`…/2026-04-01/eng`), the page says that the act was not in force
   yet. It does not say "It came into force on 1 May 2026". It says "It applies provisionally
   from 1 May 2026. Its entry into force is not known." The link to the text says "Read it from
   1 May 2026".
   If Cellar gives the entry into force, the page gives it too, in the tense of the day. On
   `/eli/agree_internation/2021/689(1)/2020-12-31/eng` it says "It applied provisionally from 1
   January 2021. It entered into force on 1 May 2021." The link says "Read it from 1 January 2021".
   The original text starts on the first day of provisional application, so the reader can read
   the text from that day (`…/2021-03-01/eng`).
6. A change or an act in this state has the label "Applies provisionally", or "Applied
   provisionally" for a past day. The label shows on History, on the page of an amending act and
   on Compare.
7. The API gives the state as `applies_provisionally` in the history. The law on a day has the
   member `provisionalApplication`, next to `deferredApplication`: that answer has no member
   `state`. Each date has `provisional` already.

## 3. Visual direction

- The status line is in the layer of the words of the viewer. It uses the status block of the
  reading card as it is.
- The state has no tone, as "Applies". There is no new colour variable.

## 4. Loading states

- Ready: as in Behaviour.
- Preparing: the panel of what is known says "Applies: provisionally from 1 May 2026, Article
  23.3.2" (PR #41). No change.
- Arriving, missing, failed, empty: no change.

## 5. Acceptance criteria

1. `/eli/agree_internation/2026/184/2026-06-01/eng` shows the status line of Behaviour, step 2,
   with the day, the clause and the notice.
2. `/eli/agree_internation/2026/184/2026-04-01/eng` does not say "came into force". It says "It
   applies provisionally from 1 May 2026. Its entry into force is not known."
3. `/api/acts/22026A00184/on/2026-06-01` gives `provisionalApplication`, with the date from 1 May
   2026 and no entry into force.
4. On a day in the past, the status line uses the past tense.
5. The status line has no tone.
6. `the-state-on-a-day.feature` has the rule, with examples on `22026A00184` on 1 April 2026 and
   on 1 June 2026.
7. `/eli/agree_internation/2021/689(1)/2021-03-01/eng` shows the text of 1 January 2021, and
   `…/2020-12-31/eng` uses the past tense.
8. 22005A0210(01) is the protocol that amends the agreement with Chile, 22002A1230(01). On its
   page for 1 June 2004, the change to Annex I applies provisionally, from 1 May 2004. The change
   to Annex III, Article 17(4) is not in force: it applies provisionally from 16 December 2004.
9. An act can apply provisionally in part. If Cellar gives no day for the place of its change, the
   change has a state that is not known, with the reason `provisional_in_part`. Example: the changes of
   22014A0611(01) to Annex IX of the EEA Agreement, from 12 April 2014 until 19 February 2025.
10. A change applies provisionally from a date for a part, if the act applies provisionally from
    that date. 22015A0508(01) amends the agreement with South Africa, 21999A1204(02). Its Article
    7(2) applies Articles 3 and 4 from 1 July 2013, and it enters into force on 1 March 2016.
    `/api/acts/21999A1204(02)/history/texts/eng/on/2014-01-01/amending/22015A0508(01)` gives the
    three changes to Protocol 1 as `applies_provisionally`, and the change to Article 108 as
    `not_in_force`.

## 6. Assumptions

- The law (decided by the owner, option 1 of the Notion issue on `MA/PROV`):
  - Before the day of provisional application, the act is not in force yet.
  - From that day until the entry into force, it applies provisionally, and it is not in force.
  - From the entry into force, it applies.

  This is a rule of `the-state-on-a-day.feature`.
- A part that applies provisionally (19 dates in Cellar, for example `22011A0618(01)`): a date for
  a part does not decide the state of the whole act. This brief adds no state "applies in part
  provisionally". A change applies provisionally from the date for the part, if Cellar gives that
  day for its place (22015A0508(01)).
- Cellar can put the code of provisional application at the start of the comment on a date, not in
  the type of the date. For example, the type is `MA/PART` and the comment is `MA/PROV V ART 7.2`. 51
  dates of 50 acts have this form. The viewer reads them as dates of provisional application
  (`the-kind-of-a-date`, revision 2).
- An act with more than one day of provisional application (for example 22005A0210(01): 1 May
  2004 and 16 December 2004) applies provisionally in part. A change applies provisionally from
  the day that Cellar gives for its place. The other provisions apply from the entry into force.
  A change with no day for its place has a state that is not known until the entry into force.
  The rules are `not-known` and `a-day-the-act-can-apply-from`, each at revision 2. As a whole, the
  act is not in force until its first day of provisional application, from the rule of how an
  amending act stands.
- The original text of an act starts on its first day of provisional application, if that day is
  before the entry into force. The rule is `the-original-text-of-an-act`, revision 2. Example:
  22021A0430(01) from 1 January 2021.
- The builder decides the keys of the messages and the form of the new `LegalState`.

## 7. Changes to docs/design.md

- The table of states: add `APPLIES_PROVISIONALLY`, "Applies provisionally".
- The term "status line": a status line is about one act. It shows where the text of the day is
  not the law on the day, or where the act applies provisionally.
- The term "tone": a state that applies provisionally has no tone.
- The review scenarios: add "Read, an act that applies provisionally",
  `/eli/agree_internation/2026/184/2026-06-01/eng`.
