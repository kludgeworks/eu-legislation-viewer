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
6. On History, on the page of an amending act and on Compare, a change or an act in this state has
   the label "Applies provisionally", or "Applied provisionally" for a past day.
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

## 6. Assumptions

- The law (decided by the owner, option 1 of the Notion issue on `MA/PROV`):
  - Before the day of provisional application, the act is not in force yet.
  - From that day until the entry into force, it applies provisionally, and it is not in force.
  - From the entry into force, it applies.

  This is a rule of `the-state-on-a-day.feature`.
- A part that applies provisionally (16 dates in Cellar, for example `22011A0618(01)`): a date for
  a part does not decide the state of the whole act. This brief adds no state "applies in part
  provisionally".
- The builder decides the keys of the messages and the form of the new `LegalState`.

## 7. Changes to docs/design.md

- The table of states: add `APPLIES_PROVISIONALLY`, "Applies provisionally".
- The term "status line": a status line is about one act where the text of the day is not the law
  on the day, or where the act applies provisionally.
- The term "tone": a state that applies provisionally has no tone.
- The review scenarios: add "Read, an act that applies provisionally",
  `/eli/agree_internation/2026/184/2026-06-01/eng`.
