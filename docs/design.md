<!-- SPDX-License-Identifier: MIT -->

# Design of the viewer

This document records the product decisions for the pages of the viewer. It is the shared
reference for design work and for reviews.

Each item has a status:

- **Convention**: the pages do this now. Change it only with a decision.
- **Open**: no decision yet. Do not treat it as a rule.

This document is in Simplified Technical English (ASD-STE100). Keep it so: short sentences, active
voice, one word for one thing.

## What is not in this document

- **Rules of the law.** The Business rules catalogue says what is true about the law: dates,
  versions, differences. This document says how a page shows it.
- **The values of the colour variables, and commands.** The source files have them. This document links to the files.
- **Decisions for one feature.** A design brief for that feature has them.

## The reader

**Convention.** The reader is a lawyer. The reader knows EU law and EUR-Lex. The reader does not
know this viewer.

Precision is more important than speed. The most important facts are dates: from when an act or a
provision applies, and until when.

## Reader tasks

**Convention.** A page helps the reader do one of these tasks.

| Task                                                                 | Page                                                                            |
| -------------------------------------------------------------------- | ------------------------------------------------------------------------------- |
| Find an act                                                          | Home                                                                            |
| See the amending acts of an act, and their state on a day            | History                                                                         |
| See what one amending act changed, and from when each change applies | The page of an amending act                                                     |
| Read the law as it was on a day                                      | Read                                                                            |
| See if the text of that day is the law on that day                   | Read: the status lines and the divergence notes                                 |
| See which acts changed one provision                                 | Read: the history of a provision                                                |
| Compare the wording on two days                                      | Compare, from the history of a provision, or from the day control with two days |
| Find which act made a change, and from when it applies               | Compare: the sidenote                                                           |
| Go to a different day, or to two days                                | The day control, on each page of an act                                         |

The amendment is the primary subject. A page shows what an amending act changed, and if each
change applies on a day. An act that has amending acts opens on History. An act that no act changed
opens on Read. The tab of the History has the label "Amending acts" and their number. The tab
does not operate if the act has no amending act and no corrigendum. If the act has no amending act
and has corrigenda, the tab gives their number also: "Amending acts (0) · Corrigenda (3)".

No tab opens Compare. The reader gets there from the history of a provision on Read, or from the
day control with two days. Compare shows two days. It does not name versions, and it has no act
filter.

The pages have no timeline. The day control sets the day of a page:

- It is one field. The reader types a day in it, or opens its calendar.
- The calendar opens on one day. On History, Read and Compare, a switch lets the reader select two
  days. The page of an amending act takes one day only.
- With two days, History lists the amending acts between the days, with their state on the later
  day, and a button opens Compare. Read goes to Compare. The acts between two days are the same
  on History and on Compare.
- With one day on Compare, the page goes to History.
- A dot marks each day from which an amending act, or a part of one, applies. The hover of the
  day names its acts, three at most, and then says how many more there are.
- The days between two days have no shade. The day of the page has a fill. The first of two days
  has an outline.
- "Previous change" and "Next change" move to the nearest day with a dot. With two days, they
  also set the day box that has the frame to that day. The frame stays on that box, so the
  reader can go from change to change.
- Without scripts, the control is a form with date boxes.

## Terms

**Convention.** Use one term for one thing, on the pages and in documents.

Each module has its own terms. The shared terms mean the same in every module. Each group below
says which module owns its terms. A term that is not settled yet is in the list of open terms of
its module.

### Shared terms

| Term             | Meaning                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| act              | A legal act, for example Regulation 2015/1998. Cite it by its number: "2015/1998".                                                                                                                                                                                                                                                                                                                                                                     |
| amending act     | An act that changes a different act.                                                                                                                                                                                                                                                                                                                                                                                                                   |
| corrigendum      | A correction of an act. It is not an amending act.                                                                                                                                                                                                                                                                                                                                                                                                     |
| version          | The text of an act from one day. It is the act as published, or a consolidated version. The pages do not use this word. They say "text": "the text of 31 December 2021".                                                                                                                                                                                                                                                                               |
| provision        | A part of the act that has legal effect and its own place: an article, a paragraph, a point, an annex or a part of an annex. A citation or a recital is not a provision.                                                                                                                                                                                                                                                                               |
| place            | A subdivision of an act, named in words as EUR-Lex names it in "Subdivision concerned": each code of Cellar's location in the words of Cellar's table of subdivisions (fd_370), and each other word as Cellar writes it (`Place`, the rule a-page-names-a-place-as-eur-lex-does). For example: "article 114 paragraph 1 unnumbered paragraph 1", "annex point 1.3.1.1 point (g)". Cellar codes a place as a location, and the text knows it by an eId. |
| the day          | The day that a page shows. The default is today. The address keeps a different day.                                                                                                                                                                                                                                                                                                                                                                    |
| the law on a day | What applies on that day. It is not always the text of a version (`LawOnADay`).                                                                                                                                                                                                                                                                                                                                                                        |

### Legal text (module `legaltext`, and the converter)

| Term          | Meaning                                                                                                                                                                                                                                                  |
| ------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| occurrence    | A subdivision as the text of one version has it, known by its eId. A provision has an occurrence in each text that has it.                                                                                                                               |
| tag           | The sign ▼ in a consolidated text that names the act that gave a provision its wording, and what the act did. EUR-Lex calls these signs tags: B, M1, C1, A1. The public model gives each tag as the act and its modification (`PublicText.Tag`).         |
| modification  | What an act did to an occurrence in one step: inserted, deleted, replaced, renumbered, amended or corrected. A tag names the act and its modification. Akoma Ntoso calls it a textual modification.                                                      |
| footnote      | A note of the text that a reference in the text points to. The notes are at the end of the text, or in a table. The word "note" alone is not a term: say footnote, sidenote or divergence note.                                                          |
| kept deletion | Words or occurrences that an act deleted, which the consolidated text keeps, marked as deleted under the ▼ tag of that act. It is not in force (`PublicText.KeptDeletion`). On Read, its ▼ tag opens the history of each deleted provision in it, below the kept deletion. The deleted words of an edit are a different thing: they are struck through. |

### Comparison (module `comparison`)

| Term                              | Meaning                                                                                                                                                                                                                                                                                                                                                            |
| --------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| comparison                        | How the text of one day differs from the text of another day. The reader asks for it on Compare.                                                                                                                                                                                                                                                                   |
| the two days of a comparison      | The days that the reader gave to Compare. From is the earlier day, To the later day.                                                                                                                                                                                                                                                                               |
| difference                        | A subdivision that differs between the two texts of a comparison: inserted, deleted, or with changed wording of its own. It is a provision, a citation or a recital.                                                                                                                                                                                               |
| identity of a difference          | The side and the eId of a difference (`DifferenceId`). A deleted difference is at its eId in the earlier text, each other difference at its eId in the later text. The later text can keep a deleted occurrence and have a live occurrence with the same eId. The address of a deleted difference has `deleted/` before the eId.                                   |
| edits                             | The inserted and deleted words of a difference. Blue shows an insertion and red a deletion.                                                                                                                                                                                                                                                                        |
| token                             | A word, a space, a punctuation mark, a number, an image, a quotation mark or a formula of a block, as the comparison reads it (`Wording`). The edits compare tokens. A formula is one token. A kept deletion has no tokens.                                                                                                                                        |
| run                               | A sequence of words of a difference that is the same in both texts, inserted or deleted. The inserted and deleted runs are the edits.                                                                                                                                                                                                                              |
| pairing                           | Which occurrence of the later text is which occurrence of the earlier text. An occurrence that an act renumbered or moved pairs with the occurrence that it was. An occurrence of the earlier text pairs with a kept deletion of the later text with the same eId, not with a live occurrence with that eId, unless the earlier text keeps that deletion too.      |
| steps                             | The changes of one provision between the two days of a comparison, oldest first: one step for each text. The changes of one act are one step (`one-act-is-one-step`). "step" has this meaning only.                                                                                                                                                                |
| attribution                       | Who made a difference: the acts that made it, in their steps, or the acts of which one made it. `Attributions` finds the attribution of each difference of a comparison, and from when the change of each act applies. The sidenote says it in words.                                                                                                              |
| sidenote                          | The note beside a difference. It names the act that made the difference, and the date. Where no known act made it, the sidenote says only the modification: "Inserted", "Deleted" or "Amended" (`modification-without-an-act`).                                                                                                                                    |
| stages                            | The parts of the work that finds the differences of a comparison, in order: `Occurrences` reads the occurrences of each text. `Pairing` pairs them. `Comparer` compares each pair (`ComparedOccurrence`, `OccurrenceEdits`). `Ordering` puts the differences in the order of the later text, and `ShownOccurrence` gives an occurrence as its difference shows it. |
| neighbour                         | An occurrence near a difference that is the same in both texts. Synopsis shows it for context.                                                                                                                                                                                                                                                                     |
| Differences, Whole text, Synopsis | The three views of a comparison. Differences shows only the differences. Whole text shows the later text with its edits in place. Synopsis shows the two texts side by side, with neighbours.                                                                                                                                                                      |

The date line of a sidenote says from when the change of each act applies (the rules of "From when a
change applies"). It names the act, its Official Journal reference, the date, and the clause that
sets the date. The clause links to EUR-Lex, at its provision: "#art_2" for Article 2, "#079.005"
for Article 79(5), "#anx_I" for Annex I (`Act.eurLex`). The page of an act that has no Formex has no
ids, and the link opens it at its start. A later act that amended the date follows the clause with
"as amended by". A later act that set a day that the clause left to it follows the clause with
"on the day set by" (`a-later-act-amended-or-set-the-date`). The forms:

| Case                                               | Words                                                                                                                                                                                             |
| -------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| One day                                            | "2017/815 · OJ L 122, 13.5.2017 · applies from 1 June 2017 · Article 2 of 2017/815"                                                                                                               |
| Only its entry into force                          | "2019/1583 · OJ L 246, 26.9.2019 · applies from 31 December 2021, its entry into force · Article 2 of 2019/1583, as amended by 2020/910"                                                          |
| From more than one day                             | "2026/449 · OJ L, 2026/449, 2.3.2026 · applies from more than one day: from 22 March 2026, its entry into force and a part from 1 October 2026 · Article 2 of 2026/449 says which part from when" |
| A clause sets the day                              | "2019/413 · OJ L 73, 15.3.2019 · applies from a date set in Article 3 of 2019/413"                                                                                                                |
| A later act set the day that the clause left to it | "… applies from 15 October 2026 · Article 2 of 2022/1190, on the day set by 2026/2284"                                                                                                            |
| A directive in force                               | "Dir. 2002/73/EC · OJ L 269, 5.10.2002 · in force from 5 October 2002 · Article 3 of Dir. 2002/73/EC"                                                                                             |
| A correction                                       | "Corrigendum 1 to 2019/103 corrects 2019/103 from 31 December 2021 · first in the text of 31 December 2021"                                                                                       |
| Nothing is known                                   | no date line                                                                                                                                                                                      |

The first line of a sidenote names the acts that made the difference, one step for each text, oldest
first (the rules of "Who made a change, and from when"). Each step says its modification and its
acts. The first word has a capital letter. The steps after it start with "then" and a lower-case
word. The forms:

| Case                                                         | Words                                             |
| ------------------------------------------------------------ | ------------------------------------------------- |
| One act                                                      | "Replaced by 2026/449"                            |
| Several steps                                                | "Inserted by 2019/103, then replaced by 2023/566" |
| Acts of one step                                             | "Replaced by 2019/103 and 2019/1583 together"     |
| Acts of one step, with the comparison limited to one of them | "Replaced by 2019/1583, together with 2019/103"   |
| Three or more acts                                           | "2017/815, 2019/103 and 2019/1583"                |

Where nothing names an act (`first-text-with-the-change`), the first line names the text where the
change first appears, and the acts that this text consolidates. It does not name an act as the one
that made the change. The page says "text", not "version". If the text consolidates no act, the words
", which consolidates …" are left out. The forms:

| Case                                             | Words                                                                                                                                                         |
| ------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| The text where the change first appears          | "Deleted in the text of 22 March 2026, which consolidates 2026/449 and Corrigendum 1 to 2026/449"                                                             |
| Nothing shows where it appears                   | "The data does not say which act amended this." The verb is the modification of the difference: inserted, deleted or amended (`modification-without-an-act`). |
| One of two acts or more made it (`no-act-named`) | "The data does not say which act deleted this. It was 2019/413 or 2021/255."                                                                                  |

On the page of an amending act, the differences that it or another act made, where the data does not
say which (`this-act-or-another`), are in a list apart, under "By this act or by 2019/413". Where
Cellar names a chapter of an annex that the text keeps flat (`chapter-the-annex-keeps-flat`), the
change shows as the differences in the points and the attachments of the chapter, under the words
"The text tags these changes in this part of the annex with 2019/413."

For a table change, the sidenote has lines for the changed cells and rows, in place of the line at
the top. Each act links to EUR-Lex. Where the words of the occurrence outside its tables also
changed, their line comes first and the cell lines follow it. That line names only the acts that
changed those words.

The changed cells and rows of one difference share one line when the line says the same thing for
each of them: the same acts in the same steps, the same dates and the same warning. What happened to
each cell, its column and its place in the table do not split a line. The table shows them. For
example, a table that 2017/815 replaced has one line for its 87 rows, not 87 lines. A line names the
columns of up to three cells, each in a different column. A line of more places, or of rows, counts
them.

A pointer on a cell or a row outlines it and its line with `--accent`, the green of selection. A
pointer on a line, or the focus on its act link, outlines the line and each cell or row that it
names. Where a change of a cell does not apply yet, the line of the cell says so and the sidenote
has the amber bar.

| Table case                                       | Words                                                               |
| ------------------------------------------------ | ------------------------------------------------------------------- |
| One changed column cell                          | "Ethephon · 2024/2609, then 2026/742"                               |
| One whole row, or a single-act blank value       | "2024/2609" (act only)                                              |
| Blank values by more than one act in one row     | "Ethephon · 2024/2609"                                              |
| Up to three cells in different columns, one line | "Position of contact person, Date of visit or interview · 2017/815" |
| More places, one line                            | "48 rows deleted, 39 rows inserted · 2017/815"                      |

Where a change does not apply on the later day of a comparison yet, a prospective amendment, the
difference has the amber bar, and its sidenote also says "2026/449 does not apply yet on 1 October
2026". For a day in the past, it says "did not apply yet". Which changes these are is the
catalogue's rule (LawOnADay.prospective).

The Differences view shows each difference, and the opening of each provision that holds
differences. A fold holds the provisions between them that are the same in both texts
(`each-occurrence-once`). The name of a fold says which provisions it holds: "Articles 2 to 5",
"Points (a) and (b)", "First and second subparagraphs", or, where it crosses provisions, "Points
11.1.3 to 11.2.7(b) (21 provisions)". A point is named with the point that it is in. The noun of a
name comes from the words of the viewer, in the language of the page, and not from the legal text:
the text has "ANNEX I" and "ANNEX II", and the name is "Annexes I and II". Where the text has a
word that the viewer has no noun for, the name keeps it: "Attachment 1-A and Attachment 1-B". In a changed
table, a run of rows that did not change is folded. The changed rows and the header rows stay, with
one row on each side of a change. Rows that a cell spans stay together. A fold of rows has at least
three rows. An annex inserted whole shows as one box, "Inserted whole · 56 provisions". The box
loads the outline of the annex, or the annex itself, only when the reader asks. Whole text shows
every provision of the later text as it reads, with the edits of each difference in place.

Beside the differences, the outline of the later text shows each branch that leads to
differences. Each branch has its count of differences, its share of them as a bar,
and a link to its first difference, down to the section of the difference. A difference that is
in no section, such as a recital, is in no branch. The outline of the later text does not list a
kept deletion. So a deleted provision with a rank that the later text keeps as a kept deletion is
in the section of the later text where it stood. For example, Attachment 6-D of 2015/1998 counts
under the annex. A deleted provision with a rank that the later text does not keep is its own
section, and so it is in no branch. Under a provision, the outline lists the
differences in its points by their own number, "(c)", or else by their position, "Art. 9, 2nd
subpara.". A provision with more than 12 such differences lists none: its count is
enough.

A difference that is a point of a list shows in its list, without the other items. Thus its
number hangs as it does on Read. If only one text has a preamble, the views say
nothing of it: the preamble is not compared (`preamble-of-one-text`).

Whole text shows the later text, so a deleted provision is not in it. The deleted provision stands
where it stood in the earlier text. It stands after the nearest provision before it
that the later text still has. If that provision is in a sibling, it stands after that sibling. If
it was the first provision in its parent, it stands before the next provision that the later text
has. For example, in Directive 2013/36 from 17 January 2025 to 11 January 2026, the deleted point
24 of Article 2(5) stands after point 23, and the deleted points (a) to (c) of Article 23(1) stand
before Article 23(2). If the later text has no provision before it or after it, it stands at the
end.

Synopsis shows the two texts side by side, provision by provision. Near each
difference it shows its neighbours. Where more than three neighbours are in a row, it shows the
first and the last, and a fold holds the others. With three or fewer, it shows all of them. Beside
each neighbour, a line says what last made it as it is (`last-change-of-a-neighbour`), with the date
of that act. A corrigendum is not named there. The forms:

| Case                              | Words                                                                                                          |
| --------------------------------- | -------------------------------------------------------------------------------------------------------------- |
| An act last changed it            | "Last changed by 2020/910 (replaced) · applies from 2 July 2020, its entry into force · Article 5 of 2020/910" |
| No act changed it                 | "As in the original act · applies from 1 February 2016 · Article 2 of 2015/1998"                               |
| No act changed it, in a directive | "As in the original act · in force from 17 July 2013 · Article 164 of Dir. 2013/36/EU"                         |

### Page words (all modules)

| Term         | Meaning                                                                                                                                                                                                                      |
| ------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| summary      | The line above the differences of a comparison: "No provisions differ", "1 provision differs" or "6 provisions differ". If one act made every difference, it adds the act: "by 2026/449" (`act-that-made-every-difference`). |
| fold         | A group that the page hides until the reader opens it: provisions, the rows of a table, or a list of dates.                                                                                                                  |
| outline      | The list of the parts of the text, beside the text. It does not list a kept deletion or a level in a cell of a table, and its titles have the words that the page prints. With no entries, it says "This version has no provisions to list."                 |
| consolidates | The page word for "includes": "the text of 22 March 2026, which consolidates 2026/449". "text" is the page word for "version" in the same way.                                                                               |

### Catalogue (module `catalogue`)

The catalogue knows the acts, their versions, their dates and their amendments, as Cellar gives
them. It also prepares the texts. The terms come from the Joint Practical Guide (JPG), EUR-Lex and
ELI where these have a term.

#### Dates and application

| Term                 | Meaning                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                         |
| -------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| date                 | A date of the data, with its kind and the clause that sets it (`ActDate`): the entry into force, the application, the taking of effect, or the day from which the Member States apply a directive. A date can be for a part of the act only (`ActDate.forPart`, Cellar's MA/PART). An act can apply provisionally from a date, before it enters into force (`ActDate.provisional`, Cellar's MA/PROV, in the type or at the start of the comment): for example, an international agreement. A change applies provisionally from a date for a part also (22015A0508(01)). The first day of a version is also a date of the data. The dates of an act are one value of the act (`ActDates`): its own dates and those of the acts that amend it. It tells from when each applies and its state on a day. |
| day                  | A day of the calendar that a rule or a page reasons about: "the day" of a page, the day from which an act applies, the day asked of the API (`/law`).                                                                                                                                                                                                                                                                                                                                                           |
| in force             | An act is in force from its entry into force (JPG 20). It can be in force before it applies.                                                                                                                                                                                                                                                                                                                                                                                                                    |
| apply                | An act applies from its date of application (JPG 20). Before that day, it is in force but does not apply yet. An act applies from more than one day where its parts apply from different days.                                                                                                                                                                                                                                                                                                                  |
| enacted text         | The Official Journal text of an act in Formex (`fmx4`), read from Cellar only when Cellar's stored date contradicts its publication-anchored clause.                                                                                                                                                                                                                                                                                                                                                            |
| source of a date     | Which source settled an `ActDate` (`ActDate.Source`): Cellar's stored date (`CELLAR`), the clause and Official Journal publication date (`CLAUSE_AND_JOURNAL`), the enacted text (`TEXT`), or left as Cellar gave it when a conflict could not be confirmed (`NOT_CONFIRMED`).                                                                                                                                                                                                                                  |
| state                | The legal state of an act, or of one change, on a day (`State`). It is the legal state only: how far a text or a preparation is, is its progress. It is never a loading state of a page.                                                                                                                                                                                                                                                                                                                        |
| deferred application | The state of an act that is in force but does not apply in full on the day yet (JPG 20.11). If a part of it applies already, its application is partial (JPG 20.12). The status line names the day from which it applies in full. It is a state of the act, not a divergence.                                                                                                                                                                                                                                   |

The values of the state, with their page words. A past day uses the past tense: "Applied", "Did
not apply yet".

| Value                | Page words                     | Meaning                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| -------------------- | ------------------------------ | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `NOT_IN_FORCE`       | "Not in force yet"             | The act is not in force yet on the day.                                                                                                                                                                                                                                                                                                                                                                                                               |
| `NO_LONGER_IN_FORCE` | "No longer in force"           | The day is after the date of end of validity of the act: a later act repealed it, or it expired. Only an act on its own is in this state, never one change. As EUR-Lex says it. The status line gives the date of end of validity and the act that repealed it: "Reg. (EU) 185/2010 is no longer in force. Its end of validity is 14 November 2015. 2015/1998 repealed it." The reader still gets its last version (the-last-version-after-a-repeal). |
| `NOT_APPLYING`       | "In force, does not apply yet" | The act is in force and does not apply yet on the day.                                                                                                                                                                                                                                                                                                                                                                                                |
| `APPLIES`            | "Applies"                      | It applies on the day.                                                                                                                                                                                                                                                                                                                                                                                                                                |
| `APPLIES_PROVISIONALLY` | "Applies provisionally" | The act applies provisionally on the day, before it enters into force: for example, an international agreement from the day that a notice in the Official Journal gives. It is not in force. Only the act itself, or a change of it, is in this state. The status line on Read says so: "22026A00184 applies provisionally. It is not in force yet, and its entry into force is not known. It applies provisionally from 1 May 2026 · Article 23.3.2 of 22026A00184. 22026X00868 set the day." |
| `IN_PART`            | "Applies in part"              | Some changes of the act apply on the day, and some do not apply yet. Only an act as a whole is in this state, never one change. "in part" is this state only.                                                                                                                                                                                                                                                                                         |
| `NOT_KNOWN`          | "In force", or "No dates"      | The data does not tell. For example, a clause sets the day by an event, or the day is between two days from which parts apply. Or the act applies provisionally in part, and the data does not tell if the change is in that part (22014A0611(01) from 12 April 2014).                                                                                                                                                                                                                                                                                                                        |

#### Amendments and the versions that include them

| Term                  | Meaning                                                                                                                                                                                                                                                                                                                 |
| --------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| amendment             | Cellar's record of what an amending act does at one place: its role, its place (a location) and its dates (`Amendment`).                                                                                                                                                                                                |
| change                | An amendment that changes the words of the text in the language (`TheHistoryOfAnAct.changesOfAnAmendingAct`). An amending act stands as its changes stand (`TheStateOnADay.Stands`: the counts of the states of its changes).                                                                                           |
| integrate             | Cellar's list of the amending acts and corrigenda of a version (`Version.integrates`, the API's `integrates`). It is EUR-Lex's verb: a consolidation integrates the amendments. Cellar's list is not always complete.                                                                                                   |
| include               | A version includes the acts that Cellar lists for it, and the acts that its text tags first (`Inclusions`). For example, the version of 767/2008 of 29 December 2017 includes 2017/2226: its text tags 17 occurrences with it, but Cellar lists it only from 11 June 2019. The pages say "consolidates" for "includes". |
| divergence            | Where the text of the day is not the law on the day: a pending amendment, an undated pending amendment or a prospective amendment (`Divergence`).                                                                                                                                                                       |
| pending amendment     | An amending act that applies on the day, but the text of the day does not include it. EUR-Lex calls these "pending amendments". If the data does not give the day from which it applies, it is an undated pending amendment.                                                                                            |
| prospective amendment | A change that the text of the day includes, but that does not apply on the day yet.                                                                                                                                                                                                                                     |
| place date            | The day that Cellar gives for a changed place: the day from which the change applies there.                                                                                                                                                                                                                             |
| version date          | The first day of the first version whose text newly tags a changed place with the amending act (`VersionDate`). A place date before it makes a pending amendment, and a place date after it a prospective amendment.                                                                                                    |
| timeline              | The versions of an act, each from its first day until the first day of the next one (`Timeline`). The pages do not show it by this name.                                                                                                                                                                                |
| publication           | How the Official Journal published an act: its ELI, its titles and its reference (`Publication`).                                                                                                                                                                                                                       |
| resource type         | The kind of an act, from the EU's resource-type authority table: `REG_IMPL`, `DIR`, `DEC` (`ResourceType`).                                                                                                                                                                                                             |
| location              | Cellar's code of a place, for example `AN PO 8.1.2.3 PTA (c)` (`Location`). The shared term "place" names it in words. The viewer finds it among the occurrences of a text (`TextOccurrences`).                                                                                                                         |
| citation              | A citation of the preamble ("Having regard to …"), as the JPG names it. The word names nothing else.                                                                                                                                                                                                                    |
| cite                  | How the Official Journal names an act: "2017/815", "Dir. 2002/73/EC" (`Act.cited`, the API's `cited`).                                                                                                                                                                                                                  |

#### Texts and their preparation

| Term        | Meaning                                                                                                                                                                                                                                                                                                |
| ----------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| text        | The text of a version in one language (`Text`). The shared term "version" says what a text is of.                                                                                                                                                                                                      |
| preparation | The building of the texts of every version of an act in one language (`Preparation`). It has a log: one entry for each start, build, postponement or failure of a text (`Preparation.Entry`). The preparing page shows it in three phases: convert the versions, match the provisions, read the dates. |
| progress    | How far a text is: waiting, converting, ready or failed (table `text_progress`). How far a preparation is: preparing, prepared or failed. How far an ingest job is: queued, running, built or failed (`IngestProgress`). The API calls it `progress`, and so do the tables.                            |
| lookup      | Asking the Publications Office for an act that the catalogue does not have yet (`Lookups`).                                                                                                                                                                                                            |

#### Pages of the catalogue

| Term                         | Meaning                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| ---------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| status line                  | One line on the Read page about one act, where the text is not the law on the day, or where the act itself applies provisionally. The order is: the act, its state, the date, the count of provisions. The status lines, the divergence notes and the dots of the outline name the same acts (the rule where-the-text-of-a-day-is-not-the-law).                                                                                                                                                                                                      |
| divergence note              | The note beside the text of Read where the text is not the law on the day. A pending amendment gets a grey note: "Not in this text". A prospective amendment gets an amber bar and a note. Where the text does not have the place of the change, the note is on the occurrence that holds it: only the heading of that occurrence gets the bar, and the note of a pending amendment goes at its end. For example, the note of an Article 18a that the text does not have is at the end of Article 18. |
| made by                      | The line of the reading card that names the acts that made the text of the version in the language of the page (`TheTextAndTheLawOnADay.theActsThatMadeATextInTheLanguage`). If the Publications Office lists acts for the version, but no act changes the text in that language, the card says that the words are the same: "Same wording in English as the text of 4 April 2022". The card still says that a new text starts on that day.                                                           |
| history                      | The list of the amending acts of an act, newest first (`ActOverTime`).                                                                                                                                                                                                                                                                                                                                                                                                                                |
| history of a provision       | The list of the acts that changed one provision, newest first (`ProvisionHistory`). Read shows it under the provision. The ▼ tag of the provision opens it. A provision that has a history and no ▼ tag has a hollow sign, ▽, in the same place. The title of the act and a deleted provision that the text keeps have a history also (`ProvisionId`). The ▼ tag of a deleted provision opens the history of that provision, not the history of the provision around it.                                                                                                                                                                                                                                                      |
| sequence                     | On the page of an amending act: changes that follow each other in the text and have the same state (`AmendingPage.Sequence`). The sequence says the state, the date and the clause one time.                                                                                                                                                                                                                                                                                                          |
| group                        | On the page of an amending act: the changes that apply from one day (`AmendingPage.Group`). The reader chooses a group to see only its changes.                                                                                                                                                                                                                                                                                                                                                       |
| a day before the act         | On Compare, where From is a day before the first version of the act: the panel says that the act did not exist yet on that day, or was not in force yet if it was adopted by then, and when it was adopted and came into force. Its first button, "Compare from 15 November 2015", compares from the first version with To, or with the first day of the second version if To is before the first version also (`Timeline.endFromTheFirst`).                                                          |
| same wording on the two days | On Compare, where the texts of the two days are the text of one version: the page says "The wording is the same on the two days." and links to Read on To.                                                                                                                                                                                                                                                                                                                                            |
| tone                         | The class that gives a state its colour: `warn` (amber: does not apply yet, or applies in part), `unknown` (the data does not tell), `not-in-force` (not in force yet, or no longer in force). A state that applies, or applies provisionally, has no tone.                                                                                                                                                                                                                                                                      |

Do not use the labels of EUR-Lex for amending acts (M1, M2). Name the act by its number.

The pages do not use these words in text that the reader sees: "late", "early", "included",
"version", "stage", "an act not known", "an act not named", "not included", "applies in parts".
Say what the reader sees. Examples: "the text", "does not apply yet", "applies from more than one
day", "a part from 1 October 2026", "the data does not say which act amended this". The pages of
the API are not in this rule: `versions` is the name of a resource of the API.

### Ingest (module `ingest`)

Ingest makes texts in the background. It uses the shared terms, the term "text" of the catalogue,
and "progress". It does not say "expression": that is Cellar's word.

| Term       | Meaning                                                                                                                                                                |
| ---------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| ingest job | The work to build one text: queued, started by a worker, then built or failed (`IngestJob`). A job that failed in a way that another attempt can help is queued again. |
| attempt    | One start of an ingest job.                                                                                                                                            |
| conversion | Making the legal-text XML of a text from its Formex, with the stylesheets of the converter (`Conversions`).                                                            |

### Content (module `content`)

Content keeps the texts and gives them to the other modules and to the API. It uses the shared
terms and the terms of the legal text. A tag of the public model is the tag of the legal text,
and a kept deletion of the public model is the kept deletion of the legal text.

| Term                      | Meaning                                                                                                                                                                                            |
| ------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| text identity             | The identity of a stored text (`TextId`). A text that is stored again with other content gets a new identity, so what another module keeps by an identity never goes stale.                        |
| legal-text                | The converter's schema: the form in which a text is stored (`Element`). It changes as the converter learns more of Formex.                                                                         |
| public model              | The form in which the API gives a text to other programs (`PublicText`). It is small, and it changes only when the meaning of a text changes.                                                      |
| block                     | A part of the public model that stands on its own lines: running text, an occurrence, a table, a figure, a quotation or a kept deletion (`PublicText.Block`).                                      |
| quotation                 | Text that an amending act quotes: the occurrences that it inserts or replaces in another act. It is not law of the act that quotes it (`PublicText.Quotation`).                                    |
| occurrence with footnotes | One occurrence and the footnotes that it refers to: what the API gives for one occurrence (`PublicText.OccurrenceWithFootnotes`). The footnotes are at the end of the text, not in the occurrence. |
| removed                   | A stored text that no longer exists: a new text replaced it, or Cellar withdrew its version (`TextRemoved`). The word "deleted" is for the law only: a modification, or a kept deletion.           |

### Cellar (module `cellar`)

Cellar names its resources with the words of FRBR. The module `cellar` uses these words, because
it knows nothing of the viewer's domain. The other modules use the shared terms. They say
"expression" or "manifestation" only about a resource of Cellar, for example where they read Cellar.

| Term          | Meaning                                                                                                                               |
| ------------- | ------------------------------------------------------------------------------------------------------------------------------------- |
| work          | What one CELEX number names: an act as published, for example 32015R1998, or a consolidated version, for example 02015R1998-20260322. |
| expression    | A work in one language. The viewer calls it a text.                                                                                   |
| manifestation | An expression in one format. The viewer reads Formex, `fmx4` (`FormexManifestation`).                                                 |
| item          | One file of a manifestation, or one zip that holds all its files.                                                                     |

### Images (module `image`)

Each image comes from a Formex TIFF file in Cellar. The viewer stores WebP images scaled and
converted for pages (`ImageRendition`) and records the source files of each stored text.

| Term               | Meaning                                                                                                                      |
| ------------------ | ---------------------------------------------------------------------------------------------------------------------------- |
| image              | A Formex graphic in a figure or inline block, identified by its Formex file name (`FILEREF`).                                |
| preview            | A stored WebP image scaled from its TIFF DPI to 120 DPI (longest side at most 1600 px), shown on pages.                      |
| full size          | A stored WebP image kept at its original Formex pixel dimensions, exposed via the API.                                       |
| conversion version | A digest of the image scaling and WebP encoding code (`RecipeVersion`). Versioned addresses change when this digest changes. |

## Principles

**Convention.**

1. **The legal text is the content.** All other elements are there to help the reader read it or
   compare it.
2. **Three layers stay apart.** The reader must see at once which layer an element is in:
   - the legal text
   - the differences: inserted, deleted and corrected words
   - the words of the viewer: sidenotes, warnings, labels, folds
3. **Show only what has legal effect.** Before you add a line or a label, ask if it changes what
   the reader does. Keep remarks about how the viewer made the data to a minimum.
4. **Do not guess.** If the data does not name an act or a date, say so. For example: "The data
   does not say which act inserted this provision. It first appears in the text of 29 December
   2017." Do not hide the difference.
5. **Give the source of each date.** Show the act, its Official Journal reference and the clause
   that sets the date.
6. **Show the day of the page.** The reader must see the day, or the two days of a comparison.
7. **Give a limit a way out.** Two days, a day of application or a provision that limits a page
   shows a link back to all.
8. **A view only formats.** Rules about the law are domain methods with tests. See the
   package documents of the view packages.
9. **The tense obeys the day.** For today or a later day: "does not apply yet". For a day in the
   past: "did not apply yet".
10. **A corrigendum is not a row of the history.** It has its own list, because it has no day from
    which it applies.

## Colour

**Convention.** A colour has one meaning. Use the colour variable, not a value. Each colour
variable has a light value and a dark value. The colour variables are in
[site.css](../viewer/src/main/resources/static/css/site.css).

| Colour           | Colour variables                | Meaning                                                                                                                                                                                                                                |
| ---------------- | ------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Green            | `--accent…`                     | Navigation and selection: links, the selected version, the selected view.                                                                                                                                                              |
| Blue             | `--ins-…`                       | Inserted words, and the sidenote of an inserted provision.                                                                                                                                                                             |
| Red              | `--del-…`                       | Deleted words, and the sidenote of a deleted provision.                                                                                                                                                                                |
| Purple           | `--corr-…`                      | A correction by a corrigendum: a difference that only corrigenda made (`corrigendum-corrects`). Its inserted words have a dotted underline and its deleted words are struck through, both purple, not blue and red.                    |
| Amber            | `--warn-…`                      | A change does not apply on the day. On Compare, the day is the later day.                                                                                                                                                              |
| Grey             | `--ink…`, `--muted…`, `--line…` | Text, less important text, and lines. A broken grey outline: the data does not give the state, or the text does not show a change (the divergence note of a pending amendment). In the outline, a hollow dot is the sign of that note. |
| Image background | `--figure-bg`                   | Paper background behind Official Journal black-ink images (`transparent` in light mode, `#fff` in dark mode).                                                                                                                          |
| Code colours     | `--code-…`                      | The parts of the code in an example of the API: blue for the name of a member or of a header, brown for a number or a literal, violet for a command. They are only in an example of the documentation of the API.                      |

Colour is not the only signal. Inserted and deleted words are `ins` and `del` elements. An amber
bar has words.

**Open.**

- Blue is also the colour of the "arriving" loading state. Red is also the colour of a failure.
  Decide if these loading states get their own colour variables.
- `--target`, `--cor-ink`, `--cor-line` and `--line-dot` have no use in the stylesheets. Delete them
  or use them.

**Contrast.** Text has a contrast of 4.5 to 1 or more with the colour that it is on, in the light
theme and in the dark theme. A test checks each pair of a text colour and a ground colour
([contrast.test.js](../viewer/src/test/css/contrast.test.js)). Add a pair to the test when a
component puts a text colour on a new ground.

## Words

**Convention.** A word of the viewer is in a bundle, not in a template, a view class, a script or
a stylesheet. The English bundle is
[words_en.properties](../viewer/src/main/resources/words_en.properties). It is the source of each
other language. Its words are in Simplified Technical English, and Vale checks them.

- A view gives a message: a key and its arguments (`Message`). It does not build a sentence. The
  bundle has the whole sentence, with a plural form for each number that the language needs.
- A message chooses a form from a constant of an enum. For example, the tense of a state:
  `{tense, select, past {applied} other {applies}}`. The tense obeys the day of the page (`Tense`).
- A sentence that has an optional part is two messages, one for each sentence. The template puts a
  space between them.
- A template gets the words of the reader from the frame of the page: `frame.words().say(…)` for
  HTML and `frame.words().text(…)` for the value of an attribute.
- The frame has one language. It is the language that the reader chose (the `language` cookie), or
  else the first language of the browser that the frame has. The frame has English only (`en-GB`).
- The legal text has its own language, in its address. The two languages can be different.
- The name of a provision is in the language of the frame. If the reader chose a language for the
  act, the name is in that language.
- The API gives data, not words. Its answer does not change with the language.
- The stored legal text has data, not words. Its HTML is stored one time for each text, for all
  readers, so a word of the viewer in it cannot follow the language of the reader. The HTML has
  the data as attributes. A script of the page says the words.
  - The head of each page lists the messages that the scripts say. The key of each starts with
    `script.` in the bundle. Such a message has only arguments of the form `{name}`. A script
    cannot choose a plural form, so write the sentence with the number at its end: "Rows that are
    the same in the two texts: 12".
  - `<viewer-says data-key="…">` shows a message in the text. Each other `data-` attribute is a
    value ([words.js](../viewer/src/main/resources/static/js/words.js)).
  - A script imports `say` from that script. For example, the hover text of a tag.
- A page script imports another page script by its path, for example `./words.js`. The import map
  of the page gives the URL with the hash (`Frame.Assets`). Add each script that is imported to
  its list.
  - The stylesheet gets the word for an image from the variable `--word-image`.
  - An element with `data-says-alt` gets its alternative text from the message with that key. The
    stored text has `alt=""` until the script sets it. For example, an image of the legal text.
- The pseudo-language `en-XA` is English with a mark on each letter. On a page in this language, a
  word without marks is a word that no bundle holds. Set the cookie `language` to `en-XA` to see
  it.

**Open.**

- Only the layout and the theme switch take their words from the bundle. The other pages change
  with the redesign of the pages.
- Some scripts have their words in the script: `copy.js`, `examples.js`, `loading.js` and
  `outline.js`. Move them to the bundle when the redesign changes their pages.
- A name that goes into a sentence can need a different form for that position. For example, a
  Dutch sentence needs "artikel 10", not "Artikel 10".

## Size and space

**Convention.** A size is a size variable, not a value. A rule that sets a font size, a space, a
radius or a text width uses a variable from the tables below. The size variables are in
[site.css](../viewer/src/main/resources/static/css/site.css), with the colour variables.

A font size and a space are in `rem`. Thus they follow the font size that the reader sets in the
browser. The pixel values in the tables are for a browser with the usual 16 px.

**Font size of the words of the viewer.**

| Size variable | Value     | Pixels | Use                                                                       |
| ------------- | --------- | ------ | ------------------------------------------------------------------------- |
| `--text-2xs`  | 0.6875rem | 11     | A small label, for example a count in the outline.                        |
| `--text-xs`   | 0.75rem   | 12     | Less important text: a note, a caption, a date below a label.             |
| `--text-s`    | 0.8125rem | 13     | The usual text of the viewer: labels, sidenotes, controls.                |
| `--text-m`    | 0.875rem  | 14     | Text that the reader reads in sentences: a warning, a row of the history. |
| `--text-l`    | 1rem      | 16     | The title of a page part.                                                 |
| `--text-xl`   | 1.125rem  | 18     | The title of a card or a panel.                                           |
| `--text-2xl`  | 1.375rem  | 22     | The title of a page, for example the title of an act.                     |

**Font size of the legal text.** The legal text is 1rem, as EUR-Lex shows it. A size in the legal
text that is relative to its line stays relative, in `em`. For example, the marker of a footnote.
A space in the legal text is the space of EUR-Lex, in `rem` or in `em`. It is not a step of the
table of spaces.

**Space.** A gap, a padding and a margin use one of these steps.

| Size variable | Value    | Pixels |
| ------------- | -------- | ------ |
| `--space-1`   | 0.125rem | 2      |
| `--space-2`   | 0.25rem  | 4      |
| `--space-3`   | 0.375rem | 6      |
| `--space-4`   | 0.5rem   | 8      |
| `--space-5`   | 0.75rem  | 12     |
| `--space-6`   | 1rem     | 16     |
| `--space-7`   | 1.5rem   | 24     |
| `--space-8`   | 2rem     | 32     |
| `--space-9`   | 2.5rem   | 40     |

**Radius.** `--radius-s` is 3 px, for a control, a mark and a note. `--radius-m` is 6 px, for a
card. `--radius-l` is 12 px, for a panel that is over the page. `--radius-round` is 999 px, for a
pill and a dot.

**Width of a line.** A border, an outline and a rule use `--border-thin` (1 px),
`--border-medium` (2 px) or `--border-thick` (3 px). They are in `px`: a line does not get thicker
with the font size.

**Text width.** `--measure-text` is 42.5rem: the column of the legal text in a comparison, and of
each text that the reader reads in sentences, for example the About page and the documentation of
the API. The column of the legal text on Read is 50rem (`.text-column` in `read-text.css`).
`--measure-wide` is 60rem: a page part with columns. `--measure-page` is 70rem: the page.
`--measure-max` is 90rem: a comparison with two texts side by side.

**Side column.** `--measure-rail` is 15.625rem: a column beside the text that is not a note. The
outline of an act, the contents of a page of reference and the column of what is known on the
preparing page use it. `--measure-note` is 13rem: a column of notes beside the text. The sidenotes
of a comparison, in each of its three views, and the notes beside the text of Read use it.

**Controls.** The height of a control is one of five steps: `--control-xs` (1.75rem),
`--control-s` (2rem), `--control-m` (2.125rem), `--control-l` (2.375rem) and `--control-xl`
(3.25rem). A square button has the same step for its width.

**A part that stays in view.** `--sticky-top` is 2.75rem: where such a part starts, below the
notice at the top of the page. `--scroll-top` is 4rem: the space above a part that the page
scrolls to, so that the part is not below a part that stays in view.

**A size or a time of one component.** A size that only one component has is a variable of that
component: the stylesheet declares it at the start of its `@scope` block, or in the rule of the
part that has it. For example, `--dot` of the day control. The time of a motion is such a variable
too, for example `--pulse-time` of the lookup of an act. A rule does not have a length or a time
as a number, except 0.

**Labels in capitals.** `--tracking-label` is 0.06em: the space between the letters of a small
label in capitals.

**Weight.** The words of the viewer have three weights: 400, 500 and 600. The legal text keeps
`bold`, as EUR-Lex shows it.

**Typeface and line height.** `--font-title` is Georgia, the typeface of a title that the viewer
writes: the title of an act, the day of a card, the heading of a panel. `--font-words` is the
typeface of the page, and `--font-mono` is the typeface of a number or a code that the reader
compares, for example the count of an entry of the outline. A mark that the viewer puts in the legal text uses it, because the legal text
has a different typeface. All other words of the viewer keep the typeface of the page.
`--leading-title` is 1.25, the line height of a title. `--leading-text` is 1.45, the line height of
words of the viewer that the reader reads in sentences. The line heights 1.4, 1.45 and 1.5 of today
become `--leading-text`.

**Layer and shadow.** `--layer-menu` is the layer of a menu or a panel that opens over the page:
the language menu, the calendar. It is above the bar of the site. `--layer-raised` is the layer of
a part that is over its neighbours in a component, for example the tip of a day in the calendar.
`--layer-notice` is the layer of the notice at the top of the page, which stays in view: it is
above the page and below a menu. `--shadow-menu` is the shadow of a menu or a panel that opens over
the page.

**How a value of today gets its variable.** The stylesheets have 19 font sizes and 25 spaces. Each
value becomes the nearest step. A value in the middle of two steps becomes the larger step.

- Font size: 10, 11 and 11.5 px become `--text-2xs`. 12 and 12.5 px become `--text-xs`. 13 and
  13.5 px become `--text-s`. 15, 15.5, 16 and 17 px become `--text-l`. 19 px becomes `--text-xl`.
  21 and 22 px become `--text-2xl`.
- The day of the Reading card is 20 px, in the middle of two steps. It stays `--text-xl`: a card is
  below the title of the page.
- Space: 3 px becomes `--space-2`. 7 and 9 px become `--space-4`. 10 px becomes `--space-5`. 14 and
  18 px become `--space-6`. 20 and 22 px become `--space-7`. 28 px becomes `--space-8`.

**Layers.** Each rule is in a cascade layer. `site.css` declares their order, the weakest first:
`tokens`, `base`, `legaltext`, `layout`, `components`. A rule in a later layer wins over a rule in
an earlier layer, whatever the selectors are. The legal text is before the pages and the
components. Thus a component can change how it shows the legal text. For example, the ledger hides
the tags.

**The legal text and the components.** Two rules keep them apart.

- The rules of the legal text are in the scope of `.legal-text`. They do not apply to an element
  that is not in a legal text.
- A stylesheet with legal text in its scope shares a class with the stylesheet of the legal text
  only on purpose: a test has the list of the shared classes of each such stylesheet. If the parts
  of the page or of the component are not in the legal text, its scope stops at the legal text:
  `@scope (.amending-page) to (.legal-text)`. Then its rules do not apply in the legal text, and
  it is not in the list.

**The base.** `site.css` has the variables and the layer `base`: the body, the page area, and three
classes that each component can use. `visually-hidden` is text for screen readers only. `link` is a
button that looks like a link. `mono` is a code or a number in the font with one width.

**Component stylesheets.** A component has one stylesheet in `static/css/components/`. It is one
`@scope` block in the layer `components`. Each class in it is in a template or a page script. A
selector has classes only, no element names.

**Components.** A component is one template in the folder `components/` of its module, one
stylesheet, and its messages in the bundle. Its input is typed and has no words: facts, addresses
and messages. The first components are those of the History page: `actStatus`, `daysBetween`,
`amendingActs`, `corrigenda` and `journalLink`. Those of the Read page are `readingCard` with
`statusLine`, and `failurePanel`. Those of the Compare page are `period` in the catalogue, and
`controls`, `sidenote` and `annexFold` in the comparison. The three views of a comparison have the
same controls and the same sidenote. These parts have a component stylesheet and a template that is
not in `components/` yet: the head of an act (`act-head.css`), the day control
(`day-control.css`), the text of Read with its marks (`read-text.css`), the preparing page
(`preparing.css`), the notice above the text (`arriving.css`), the outline (`outline.css`), the
column of the differences (`differences.css`) and the ledger of two texts (`ledger.css`). Read
and the three views of Compare have the same outline: the outline of a comparison has counts
(`counted`) and can be a rail. The layout of a page is a stylesheet in
`static/css/pages/`, in the layer `layout`.

- A component has fixtures with names: each state that a review must see. A test writes each
  fixture in English and in the pseudo-language, and fails on a word that is not from the bundle.
  For example,
  [ComponentsTest](../viewer/src/test/java/dev/groknull/kludgeworks/eu/legislation/viewer/catalogue/web/view/ComponentsTest.java).
- The root class of a component is its name, for example `amending-acts`. Do not use it for a
  different thing.
- A state of a part that the server gives is in a data attribute, for example
  `data-tone="warn"`, not in a class: a test finds each class of a stylesheet in a template or a
  page script.
- A class in a component must not have the name of a class of the base. Such a rule is not in a
  scope, so it also applies to the element of the component. For example, `.link`.
  Tests check the layers and the component stylesheets
  ([stylesheets.test.js](../viewer/src/test/css/stylesheets.test.js)).

**Check.** Stylelint applies a strict rule set to the stylesheet of each component and of each
page ([.stylelintrc.json](../.stylelintrc.json)). `site.css` and `legaltext.css` have a smaller
rule set: they have selectors with element names, and `legaltext.css` has the spaces of EUR-Lex.
In the stylesheet of a component or of a page:

- A colour, a font size, a font weight, a space, a radius and a shadow are variables.
- There is no `px` and no colour value.
- A property has its logical name, for example `margin-inline-start`.
- The properties of a rule are in the order of the alphabet.
- Each feature is in Baseline "widely available". `@scope` is the one exception. A property that
  is not in Baseline goes in a feature query (`@supports`) in its rule. For example, a part that
  scrolls sets `overscroll-behavior` and `scrollbar-gutter` in this way: a browser without them
  scrolls as before.

**Open.**

- `--control-s` and `--control-m` differ by 2 px. Decide if they become one step.

## Layout and width

**Convention.**

- The layout adapts to the width of the window with grids and maximum widths. The stylesheets have
  no breakpoints for width.
- The legal text has a maximum line length. The text column does not grow with the window.
- A wide table scrolls in its own box. The page does not scroll sideways.
- Light theme and dark theme have the same layout.
- Motion stops for a reader who asks for reduced motion.

**Convention: responsive, not phone-specific.** A page must stay usable when the window gets
narrower or wider. Do not design a different layout for a phone.

**Open.** The widths for a review. The snapshot tool uses 1440 px only. A proposal: 1440 px and
1024 px.

## Loading states

**Convention.** Each page that loads data has these loading states. Design all of them.

| Loading state | What the reader sees                                                              |
| ------------- | --------------------------------------------------------------------------------- |
| Preparing     | The stages, the progress, and what the viewer knows about the act already.        |
| Arriving      | The frame of the page, with the text to come.                                     |
| Ready         | The text or the comparison.                                                       |
| Missing       | The version does not exist in the language. The page offers a different language. |
| Failed        | What failed, and a link to EUR-Lex.                                               |
| Empty         | No differences, or no results. The page says so in words.                         |

**Convention.** A page that waits for the Publications Office shows a second line after 15 s: "The
Publications Office is slow to answer." The line needs no script. If the wait stops, the page shows
the Failed loading state. Example: the home page, when it looks up an act that the catalogue does
not have yet (`catalogue/home.jte`).

**Convention.** An act's page whose act the catalogue does not have yet keeps its address. It
says "Looking up reg/2005/396 at the Publications Office…" at once, and the viewer looks the act
up in the background. When the act arrives, the page becomes the page of its address
(`catalogue/actlookup.jte`). If no act has the address, the page says "No act has this address",
with 404 and a link to Find an act (`catalogue/nosuchact.jte`). If the Publications Office does
not answer, the page shows the Failed loading state, with Try again.

**Convention.** A change of the page morphs the whole page. A link or a form of a page of an act
asks for the new page, and htmx morphs `#page` into the answer (`outerMorph`). An element that is
the same in the two pages stays as it is. Thus the reader keeps the place in the text and the
focus.

- An element that builds its own content keeps it through a morph: it has `hx-preserve` and an id
  that has its state. The text has the identity of its text as its id (`text-317`), and so has
  its outline. The day control has its days in its id. If the id is the same after the morph, the
  element stays. If the id is different, the new element takes its place.
- A text that stays is not loaded again. A change of day that gives the same text sends no request
  for the text.
- A script that puts marks in the legal text removes its marks first, and then puts the marks of
  the page as it is now (`divergence-notes.js`, `tags.js`). The marks are thus those of the day.
- htmx moves a kept element out of the page for the morph, and the page scrolls. `loading.js` puts
  the reader back at the same place in a text that stayed, and gives the focus to the new day
  control if the focus was in the day control.

**Convention.** The server tells a page when its state changes, and the page asks for itself
again. The page of an act that the viewer prepares listens to a stream. The stream sends the event
`render` when the preparation changes, and `done` when it is complete. The stream sends no HTML.
For each event the page asks for its address again and morphs into the answer. The Read page of a
text that the viewer prepares does the same.

## Content that breaks layouts

**Convention.** Check a design against these.

- A long title: 2013/36 has a title of more than 40 words.
- Deep provisions: point 8.1.2.3(c) of the Annex to 2015/1998.
- Large tables with changed rows: the Annex to 2015/1998.
- Footnotes that provisions refer to.
- An annex that an act inserts whole.
- An act with many versions: 2015/1998 has 23.
- An act with one version: 2016/679.
- A language that a version does not have: Irish for 2015/1998 on 31 December 2021.

## The header of the Official Journal

**Convention.** The text of an act as published starts with the head of its page in the Official
Journal, as EUR-Lex prints it (`oj-hd-*`, `JournalHeader`, `legaltext/shared/journalHeader.jte`).
It is legal text. It is one row with a rule under it, and it has four cells: the date, the
language, the name of the Journal, and the reference of the act. The reference has one of two
forms:

- An act in an issue, until 30 September 2023: the series, the issue and the page. For example,
  "14.11.2015 EN Official Journal of the European Union L 299/1" for 2015/1998.
- An act that the Journal published on its own, from 1 October 2023: the name of the series and
  the number of the act in the series. For example, "6.9.2024 EN Official Journal of the European
  Union L series 2024/2181". In the C series, the number starts with "C/": "C series
  C/2024/4016". The name of the series is in the language of the text, as EUR-Lex prints it
  (`Language.series`).

EUR-Lex prints the second form in two rows, with the flag of the EU and a line break in the name
of the Journal. The viewer uses one row for the two forms. The flag and the layout have no legal
effect. A text of the Journal of the Communities, before 1 February 2003, and a consolidated
version have no header.

## Images

**Convention.** On Read and Compare, each figure whose Formex image file is saved shows its preview
WebP image left-aligned, followed by its caption and any text description (`legaltext/figure.jte`),
without a link wrapper. Each inline image shows its WebP image directly (`legaltext/img.jte`).

- Every shown image has non-empty alternative text from its kind (`Character`, `Form`, `Formula`,
  `Signature`, `Technical diagram`, `Figure` or `Image`) (`LegalRenderer.imageAlt`).
- Every shown image sits on `--figure-bg`, so dark-mode pages keep black Official Journal line art
  readable.
- When a text has no saved location for that image file in Cellar metadata (or a view renders
  without a text identity), the page keeps the italic `[image]` placeholder and does not request
  an image URL.
- In Compare (`image-shows-before-and-after`), two figures with different Formex image files are not
  pixel-diffed. Differences and Whole text show both the old figure in a `--del-ink` frame and the
  new figure in an `--ins-ink` frame (or `--corr-ink` when only corrigenda changed it). Synopsis
  hides inserted figures under From and deleted figures under To. A block that holds a figure
  compares by its pieces (`block-with-a-figure-compares-by-its-pieces`), so the figure stays in its
  place while surrounding words and captions show edits word by word.

## Review scenarios

**Convention.** A review uses real acts. These addresses show the important cases. Add the address
of the viewer before each path.

| Case                                                                                           | Path                                                                                   |
| ---------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------- |
| Home, with results                                                                             | `/?q=aviation+security`                                                                |
| History, with an act that applies from more than one day and a day that the data does not give | `/eli/reg/2018/1862/eng/history?on=2022-08-01`                                         |
| History, two days                                                                              | `/eli/reg_impl/2015/1998/eng/history?from=2020-07-02&to=2021-03-15`                    |
| An amending act that applies from more than one day, two days                                  | `/eli/reg/2018/1862/eng/history/32022R1190?on=2022-08-01`                              |
| An act that no act changed opens on Read                                                       | `/eli/reg/2016/679/eng`                                                                |
| Read the law on a day                                                                          | `/eli/reg_impl/2015/1998/2021-12-31/eng`                                               |
| Read, a pending amendment: an act applies that the text does not have, with divergence notes   | `/eli/reg_impl/2015/1998/2017-06-03/eng`                                               |
| Read, the act itself does not apply yet                                                        | `/eli/reg/2016/679/2017-01-01/eng`                                                     |
| Read, an act that applies provisionally and is not in force | `/eli/agree_internation/2026/184/2026-06-01/eng` |
| Read, prospective amendments: provisions that do not apply yet                                 | `/eli/reg/2008/767/2018-01-01/eng`                                                     |
| Read, an undated pending amendment                                                             | `/eli/reg/2018/1862/2026-11-17/eng`                                                    |
| Read, the history of a provision: the ▼ tag of Article 6(2)                                    | `/eli/reg/2008/767/2026-11-17/eng#art_6`                                               |
| Read, the history of a deleted provision                                                       | `/eli/reg_impl/2018/2019/2025-06-23/eng`                                               |
| Read, the history of the title                                                                 | `/eli/dir/2013/36/2026-01-11/eng`                                                      |
| Read, no text in the language                                                                  | `/eli/reg_impl/2015/1998/2021-12-31/gle`                                               |
| Compare, Differences                                                                           | `/eli/reg_impl/2015/1998/eng/compare?from=2021-07-01&to=2021-12-31`                    |
| Compare, Whole text                                                                            | the same, with `&view=whole`                                                           |
| Compare, Synopsis                                                                              | the same, with `&view=synopsis`                                                        |
| Compare, a day on which an act applies that the text of the day does not have                  | `/eli/reg_impl/2015/1998/eng/compare?from=2016-02-29&to=2017-06-03`                    |
| Compare, changes that do not apply on the later day                                            | `/eli/reg/2018/1862/eng/compare?from=2021-08-03&to=2022-08-01`                         |
| Compare, one provision: the wording on the two days and the steps                              | `/eli/reg/2008/767/eng/compare?from=2017-12-29&to=2026-06-12&occurrence=art_6%2Fpar_2` |
| Preparing                                                                                      | `/eli/reg/2010/185/eng`, the first time                                                |

`mise run ui:snapshots` saves each of these pages, and Home before a search, in the light theme
and the dark theme. See
[snapshots.py](../tools/tasks/ui/snapshots.py). The saved pages have no scripts. Check interactions
in the viewer while it runs.

## Source files

| Subject                                    | File                                                                                                                                                              |
| ------------------------------------------ | ----------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Colour and size variables, the base        | [site.css](../viewer/src/main/resources/static/css/site.css)                                                                                                      |
| The notice, the site bar, the theme switch | [components](../viewer/src/main/resources/static/css/components): `site-notice.css`, `site-bar.css`, `theme-switch.css`                                           |
| The words of the viewer in English         | [words_en.properties](../viewer/src/main/resources/words_en.properties)                                                                                           |
| The pages                                  | [pages](../viewer/src/main/resources/static/css/pages), one stylesheet for the layout of each page                                                                |
| The loading states of a page of an act     | [act-page.css](../viewer/src/main/resources/static/css/pages/act-page.css), and `skeleton.css` and `loading-part.css` in the components                           |
| Compare                                    | [components](../viewer/src/main/resources/static/css/components): `period.css`, `controls.css`, `differences.css`, `sidenote.css`, `ledger.css`, `annex-fold.css` |
| The legal text                             | [legaltext.css](../viewer/src/main/resources/static/css/legaltext.css)                                                                                            |
| Templates                                  | [viewer/src/main/jte](../viewer/src/main/jte)                                                                                                                     |
| Scripts                                    | [viewer/src/main/resources/static/js](../viewer/src/main/resources/static/js)                                                                                     |
| Snapshots for a review                     | [snapshots.py](../tools/tasks/ui/snapshots.py)                                                                                                                    |
