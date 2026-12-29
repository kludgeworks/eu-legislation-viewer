# SPDX-License-Identifier: MIT
Feature: The versions of an act
  The versions of an act in a language: its original text, as the Official Journal published it,
  and its consolidations, in date order. Each version starts on its date and applies until the next
  version starts. The feature "The text of a version" tells which text a version has.

  @principle:entry-into-force-and-application
  Rule: the-original-text-of-an-act · The original text of an act
    # @start region="the-original-text-of-an-act"
    The original text starts on the entry into force of the act.

    If the whole act applies provisionally before it enters into force, the original text starts
    on the first day from which it applies provisionally. From that day, the act binds the parties.

    A consolidation can start before the entry into force, for example after a corrigendum. Then
    the original text starts on its date of document, if that day is before the consolidation. So
    the reader can compare the act as published with the corrected text.

    The dates of the act can give no day for its entry into force. Then the original text starts
    on the earliest day that Cellar lists as the entry into force of the work. If Cellar lists no
    such day, the original text starts on the date of document.
    # @end

    Example: An act with a first consolidation that comes after its entry into force
      Given the act 2015/1998 as Cellar has it
      Then in English, the first version is the original text of 15 November 2015
      And the next version is the consolidation of 29 February 2016

    Example: A corrigendum before the entry into force
      Given the act 2020/1812 as Cellar has it
      Then in English, the first version is the original text of 1 December 2020
      And the next version is the consolidation of 2 December 2020

    Example: An agreement that applies provisionally before its entry into force
      Given the act 22021A0430(01) as Cellar has it
      Then in English, the first version is the original text of 1 January 2021
      And the next version is the consolidation of 1 December 2021

    # Cellar lists 1 May 2026 as the entry into force of the work. The date of document is 17
    # January 2026.
    Example: An agreement with no day for its entry into force in its dates
      Given the act 22026A00184 as Cellar has it
      Then the entry into force of 22026A00184 is a placeholder
      And in English, the first version is the original text of 1 May 2026

    # Cellar lists no entry into force of the work.
    Example: An act with no day for its entry into force
      Given the act Decision 2015/435 as Cellar has it
      Then Cellar has no dates of Decision 2015/435
      And in English, the first version is the original text of 17 December 2014
      And the next version is the consolidation of 7 August 2017

    # Cellar has a consolidation of 27 November 2013, the day of the entry into force, in each
    # language of the act.
    Example: A consolidation on the day of the entry into force, in each language
      Given the act 1073/2013 as Cellar has it
      Then the act has no original text
      And in English, the first version is the consolidation of 27 November 2013

    # The date of document is 18 December 2012.
    Example: A consolidation before the date of document
      Given the act Decision 2012/827 as Cellar has it
      Then the act has no original text
      And in English, the first version is the consolidation of 3 December 2012

    # Cellar gives 6 July 2020 for the entry into force. The check against the text corrects it.
    Example: An entry into force that the check against the text corrects
      Given the act 2020/910 as Cellar has it
      Then 2020/910 enters into force on 2 July 2020
      And in English, the first version is the original text of 2 July 2020

  # Reason: each language version of an act is authentic by itself. So the text in one language is
  # not the text in another language.
  Rule: no-other-language-replaces-it · No other language replaces a missing language
    # @start region="no-other-language-replaces-it"
    A version is in a language only if Cellar has the Formex of the version in that language. If
    Cellar has no Formex of a version in the language of the reader, the viewer has no text of that
    version in that language. The viewer does not show the text in a different language. In that
    language, the reader goes from the version before it to the version after it. On a day of a
    version that is not in the language of the reader, the reader gets that version without its
    text.
    # @end

    Example: An act without Irish
      Given the act 2015/1998 as Cellar has it
      Then in Irish, the act has no version

    Example: Consolidations without Croatian
      Given the act 185/2010 as Cellar has it
      Then in Croatian, the first version is the original text of 25 March 2010
      And the next version is the consolidation of 1 March 2015

    Example: A day of a consolidation without Croatian
      Given the act 185/2010 as Cellar has it
      Then in Croatian, on 1 June 2012 the reader gets the consolidation of 21 March 2012
      And that version has no Croatian text

  Rule: today-is-the-day-in-brussels · Today is the day in Brussels
    # @start region="today-is-the-day-in-brussels"
    For the viewer, today is the date in Brussels: the EU adopts its acts there, and the Official
    Journal dates them there. So near midnight, today can be a different day for the reader.
    # @end

    Example: A short time after midnight in Brussels, in winter
      When the clock shows 23:30 UTC on 31 December 2025
      Then today is 1 January 2026

    Example: A short time before midnight in Brussels, in summer
      When the clock shows 21:59 UTC on 30 June 2026
      Then today is 30 June 2026

  # The decisions of the viewer

  # A part that applies on the first day of the text applies in that text. So that day counts.
  @principle:entry-into-force-and-application
  Rule: the-dates-the-original-text-shows · The days from which the act applies, in its original text
    # @start region="the-dates-the-original-text-shows"
    The original text tells from which day the act applies, if the act does not apply in full from
    the first day of the text:
    - The day is the earliest date of the act on or after the first day of the text. An entry into
      force is not such a date.
    - The act applies in part from that day if each of its other dates on that day is for a part.
    - The text also tells the day from which the whole act applies, if that day is later. This also
      applies if that day is after the end of the original text.

    A consolidation tells none of this.
    # @end

    Example: An act that applies in part from the first day of its original text
      Given the act 2018/1862 as Cellar has it
      Then 2018/1862 has a date for a part on 27 December 2018
      And in English, the first version is the original text of 27 December 2018
      And the original text of 27 December 2018 tells that the act applies in part from 27 December 2018, and in full from 7 March 2023
      But the consolidation of 1 August 2022 tells no day from which the act applies

    Example: An act that applies two years after its entry into force
      Given the act 2016/679 as Cellar has it
      Then the original text of 27 April 2016 tells that the act applies from 25 May 2018

    Example: An agreement that applies in full from the first day of its original text
      Given the act 22005A0210(01) as Cellar has it
      Then on 1 May 2004, 22005A0210(01) applies provisionally
      And the original text of 1 May 2004 tells no day from which the act applies

    Example: An act that applies in part from a day after the first day of its original text
      Given the act 2023/2713 as Cellar has it
      Then in English, the first version is the original text of 9 December 2023
      And the original text of 9 December 2023 tells that the act applies in part from 1 October 2024
