<!-- SPDX-License-Identifier: MIT -->

# Design of the viewer

This document says what the viewer is for, and what a page must not do. Read it before you start
work on a page.

A sentence is in this document only if these three statements are correct:

- The owner decided it.
- It applies to more than one page.
- No source file and no test can say it.

This document gives the current decisions only. Git has the history.

## Purpose

A reader is here to read an act as each amending act left it, and to see what that act changed and
from when.

## The reader

The reader is a lawyer. The reader knows EU law and EUR-Lex. The reader does not know this viewer.

Precision is more important than speed. The most important facts are the acts and the days: which
act made a change, and from which day the change applies.

## The model

The viewer works as a repository of versions does. A page uses the words of the law, not the words
of a repository.

| In a repository of versions | In the viewer                                     |
| --------------------------- | ------------------------------------------------- |
| A repository                | An act                                            |
| A tag                       | An amending act: it gives the text after that act |
| The first commit            | The act as adopted                                |
| The changes of a tag        | The changes of an amending act                    |
| A changed part of a file    | A change in a provision                           |
| The list of changed files   | The outline, with the changed provisions          |
| A comparison of two tags    | A comparison of the text after two amending acts  |
| The history of a file       | The history of a provision                        |

The objects are the act, the amending act, the provision and the change. A day is not an object.
The day from which a change applies is a property of the amending act and of each change.

One amending act is one entry, also when its parts apply from different days. A case that does not
agree with the model becomes a note at its place. It does not become a new object or a new page.

## The places

The viewer has two places:

- Find: the reader gives a number or an address and gets the act after its last amending act.
- The act: the text after one amending act, with the changes of that act in their position.

## The act: what is most important

The order gives the importance. An item that is higher gets the better position.

1. Which act this is: the title, as the Official Journal gives it.
2. Which text this is: the amending act, and the day from which it applies.
3. The text, with the changes in their position.
4. At a part that applies from a different day: that day.
5. The number of provisions that are different, with the step to the next and to the previous.
6. The outline, with the changed provisions.
7. The list of amending acts.
8. The history of one provision, when the reader asks for it.
9. The official text on EUR-Lex.
10. The statement that the text is not official.
11. Find, and the language.

An act that no act changed has the same place with fewer items. An item that has no content is
not on the page. It does not show as empty.

## What a page does not have

- A control for a day, and the law on a day.
- Words that change with the date of the visit. The page is the same next year.
- A state of an act, such as in force or not in force.
- An end date of an amending act.
- A version that is not the text after an amending act.
- A page for the history, a page for one amending act, and a page for a comparison.
- More than one view of the same changes.
- An identifier of the data. The address and EUR-Lex have it.
- A title, a topic or a summary that the viewer wrote.

## Words

- Entry into force and application are two different facts. "Applies from" gives the day from
  which the text changes. "In force from" gives only the entry into force of an act.
- The line of an amending act gives one day: the day from which the act applies in general. A part
  with a different day gives its day at the part.
- Where an act gives an event and not a day, the page gives the words of the act. The viewer does
  not calculate a day.
- A title is the full title of the Official Journal. The viewer does not cut it.
- The list of amending acts has the order of EUR-Lex: by publication, the oldest first.
- A corrigendum is a statement below the list, with a link to EUR-Lex. It is not an entry.
- The clause that sets a day shows when the reader opens one change.

## Business rules

A business rule is something that the viewer must know to show EU legislation correctly, and that
the EU's data does not state. We find each rule in the corpus, and an act from the corpus shows it.

## Where other information is

| Information                            | Example                                                               | Place                                           |
| -------------------------------------- | --------------------------------------------------------------------- | ----------------------------------------------- |
| A business rule                        | From which day an act applies when it gives only its entry into force | The catalogue of business rules                 |
| The meaning of a term of the law       | What a provision is                                                   | The catalogue of business rules                 |
| What a page does for a task            | The sign at a changed provision opens the change                      | The browser test of that task                   |
| A limit with a number                  | How many lines a page has above the legal text                        | A test that counts it and fails above the limit |
| A colour, a dimension or a space       | The colour of inserted words                                          | The stylesheet                                  |
| A term of the code                     | The name of the step that pairs two texts                             | The class and its description                   |
| The reason for one feature             | Why the list of amending acts has the order of EUR-Lex                | The issue and the pull request of that feature  |
