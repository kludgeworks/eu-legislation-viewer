# SPDX-License-Identifier: MIT
Feature: What a comparison covers
  Which two versions a comparison is between, and which acts it shows. A comparison compares the
  law on two days, From and To, in a language. The days are those of the timeline of the act in
  the language.

  Rule: the-two-days-of-a-comparison · The two days of a comparison
    The two days of a comparison come from the days that the reader gives, in this order:
    1. A day that the reader gives stays as given: it need not be the first day of a version.
    2. Without To, To is the first day of the version that applies on the day that the reader
       asks. If no version applies on that day, To is the first day of the latest version.
    3. Without From, From is the first day of the version before the version of To. If the
       version of To is the first version, From is the day of To, and To is the first day of the
       version after it.
    4. If From is after To, the two days change places.

    Example: No days: the version that applies, and the version before it
      Given the act 2015/1998 as Cellar has it
      When the reader gives no days on 24 November 2026
      Then the comparison is from 22 March 2026 to 1 October 2026

    Example: No days: the first version applies
      Given the act 2018/1862 as Cellar has it
      When the reader gives no days on 1 January 2019
      Then the comparison is from 27 December 2018 to 11 June 2019

    Example: No days: no version applies yet
      Given the act 2018/1862 as Cellar has it
      When the reader gives no days on 1 December 2018
      Then the comparison is from 3 August 2021 to 1 August 2022

    Example: Only To
      Given the act 2015/1998 as Cellar has it
      When the reader gives only To 3 June 2017
      Then the comparison is from 15 November 2015 to 3 June 2017

    Example: Only To, in the first version
      Given the act 2018/1862 as Cellar has it
      When the reader gives only To 1 January 2019
      Then the comparison is from 1 January 2019 to 11 June 2019

    Example: Only From
      Given the act 2015/1998 as Cellar has it
      When the reader gives only From 29 February 2016, on 24 November 2026
      Then the comparison is from 29 February 2016 to 1 October 2026

    Example: From after To
      Given the act 2015/1998 as Cellar has it
      When the reader gives From 3 June 2017 and To 29 February 2016
      Then the comparison is from 29 February 2016 to 3 June 2017

  @revision-2
  Rule: a-comparison-is-of-two-versions · A comparison is of two versions
    A comparison is between the first days of two versions, the earlier first.

    Example: The first days of two versions
      Given the act 2015/1998 as Cellar has it
      Then a comparison is of the versions of 29 February 2016 and of 7 June 2017

    Example: A day that starts no version
      Given the act 2015/1998 as Cellar has it
      Then no comparison is at 3 June 2017 and 7 June 2017

    Example: The later version first
      Given the act 2015/1998 as Cellar has it
      Then no comparison is at 7 June 2017 and 29 February 2016

  Rule: one-version-a-day-in-each-language · One version a day in each language
    In one language, at most one version starts on a day. The original text and a consolidation
    can start on the same day in different languages. The version of a day is the one in the
    reader's language.

    Example: The original text and a consolidation of the same day
      Given the act Directive 2013/36 as Cellar has it
      Then in Croatian, the version of 17 July 2013 is the original text
      And in English, the version of 17 July 2013 is the consolidation

  @revision-2
  Rule: the-acts-a-version-includes · The acts that a version includes
    A version includes these acts:
    - the acts that Cellar lists for it
    - the acts that its own text tags first: no earlier version includes them, by Cellar's list or
      by the tags of an earlier text that the viewer builds

    The text tags an act at a provision, at a deleted provision that it keeps, at its title, or
    elsewhere in the text. If the viewer does not build a text, only Cellar's list counts for it.

    Example: An act that the text tags before Cellar lists it
      Given the act 767/2008 as Cellar has it
      And the viewer builds its texts where the converter has a sample
      Then Cellar lists Corrigendum 5 to 767/2008 for the version of 29 December 2017
      And the version of 29 December 2017 includes Corrigendum 5 to 767/2008, 2017/2226

    Example: The acts of two versions, in the order of the versions
      Given the act 2015/1998 as Cellar has it
      And the viewer builds its texts where the converter has a sample
      Then the acts between the versions of 1 April 2020 and of 15 March 2021 have this order: 2020/910, 2019/413, 2021/255

    Example: A text that the viewer does not build
      Given the act 767/2008 as Cellar has it
      Then the version of 29 December 2017 includes Corrigendum 5 to 767/2008

    Example: An act that the text tags only at deleted provisions that it keeps
      Given the act 2018/2019 as Cellar has it
      And the viewer builds its texts where the converter has a sample
      Then the text of 20 February 2025 tags 2019/2072 only at deleted provisions that it keeps

  @revision-2
  Rule: the-acts-between-two-versions · The acts between two versions
    The acts between two versions are the acts that the versions after From include, up to and
    with To (the-acts-a-version-includes). They are in the order of the versions. Corrigenda are
    among them.

    Example: An act that a version between includes, and a corrigendum
      Given the act 767/2008 as Cellar has it
      And the viewer builds its texts where the converter has a sample
      Then the acts between the versions of 18 October 2013 and of 29 December 2017 include 2017/2226
      And the acts between the versions of 18 October 2013 and of 29 December 2017 include Corrigendum 5 to 767/2008

    Example: A text that the viewer does not build
      Given the act 767/2008 as Cellar has it
      Then the acts between the versions of 18 October 2013 and of 29 December 2017 do not include 2017/2226

  Rule: one-act-between-the-versions · The changes of one act
    A comparison can show the changes of one act only if that act is between its two versions.

    Example: An act between the versions, and one that is not
      Given the act 2015/1998 as Cellar has it
      Then a comparison of the versions of 29 February 2016 and of 7 June 2017 can show the changes of 2017/815 only
      But a comparison of the versions of 29 February 2016 and of 7 June 2017 cannot show the changes of 2021/255 only
