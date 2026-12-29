# SPDX-License-Identifier: MIT
@principle:days-from-cellar
Feature: From when a change applies
  The sidenote of a difference says, for each act that made it, from when the change applies. The
  date comes from the act's dates in Cellar.

  # A stale day: the earlier text does not have the change.
  Rule: a-stale-day-of-cellar · A day of Cellar that is not after From
    # @start region="a-stale-day-of-cellar"
    Cellar can give a day for the change at the occurrence. That day can give the date only if it is
    after From. A day that is not after From is stale.
    # @end

    Example: Cellar's day is not after From, so it is stale
      Given the comparison of the texts of 2015/1998 of 1 July 2021 and of 31 December 2021
      And Cellar dates the change of 2019/103 at the occurrence from 1 February 2019
      When the reader asks from when the change of 2019/103 applies
      Then it applies from more than one day
        | from             | what                 |
        | 1 February 2019  | its entry into force |
        | 31 December 2021 | a part               |

    Example: Cellar's day is after From, so it gives the date
      Given the comparison of the texts of 2015/1998 of 22 March 2026 and of 1 October 2026
      And Cellar dates the change of 2026/449 at the occurrence from 1 October 2026
      When the reader asks from when the change of 2026/449 applies
      Then it applies from 1 October 2026

  @principle:no-guess
  Rule: the-clause-of-the-date · The clause that sets the date, and the acts that moved it
    # @start region="the-clause-of-the-date"
    The sidenote names the clause of the act that sets the date. The acts that amended that clause
    moved the date, and the sidenote names them. If Cellar does not know the day and names no
    clause, the sidenote says nothing of when the change applies.
    # @end

    Example: The clause that sets a day of application
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 7 June 2017
      When the reader asks from when the change of 2017/815 applies
      Then Article 2 is the clause that sets the date

    Example: A clause that sets a day that Cellar does not know
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      When the reader asks from when the change of 2019/413 applies
      Then it applies from a day that Cellar does not know
      And Article 3 is the clause that sets the date

    Example: A different act moved the date
      Given the comparison of the texts of 2015/1998 of 1 July 2021 and of 31 December 2021
      When the reader asks from when the change of 2019/1583 applies
      Then 2020/910 moved the date

    Example: No act moved the date
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 7 June 2017
      When the reader asks from when the change of 2017/815 applies
      Then no act moved the date

    Example: An event sets the day, and Cellar names no clause
      Given the comparison of the texts of 917/2004 of 1 May 2004 and of 24 August 2004
      When the reader asks from when the change of 1484/2004 applies
      Then the sidenote says nothing of when it applies

  @principle:a-corrigendum-corrects
  Rule: corrigendum-corrects-from-the-start · A corrigendum corrects from the start
    # @start region="corrigendum-corrects-from-the-start"
    A corrigendum corrects its act from the start. The start is the earliest day from which the
    act applies, or the entry into force if the act has no day of application. The sidenote also
    names the first text between the two days that has the corrigendum.
    # @end

    Example: A corrigendum of an act with a day of application
      Given the comparison of the texts of 2015/1998 of 1 July 2021 and of 31 December 2021
      When the reader asks from when the change of Corrigendum 1 to 2019/103 applies
      Then it corrects 2019/103 from 31 December 2021
      And the first text between the two days that has it is of 31 December 2021

    Example: A corrigendum of an act that has only its entry into force
      Given the comparison of the texts of 2015/1998 of 1 April 2023 and of 26 May 2024
      When the reader asks from when the change of Corrigendum 1 to 2024/1255 applies
      Then it corrects 2024/1255 from 26 May 2024
      And the first text between the two days that has it is of 26 May 2024

  # The decisions of the viewer

  @principle:acts-between-the-texts
  Rule: the-days-of-a-part · The days of an act that the sidenote names for a part
    # @start region="the-days-of-a-part"
    The sidenote can name an act for a part of it that starts to apply between the two texts. Then
    only the dates of the act after the earlier day and not after the later day can give the date
    of the change.
    # @end

    Example: A directive that applies in part from the day of the later text
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      And the difference at the inserted article 3 paragraph 1 point (9a)
      When the reader asks which acts made the change
      Then the sidenote names Directive 2024/1619 for its part that applies from 11 January 2026

  @principle:entry-into-force-and-application
  Rule: a-day-apart-from-the-act · A change that does not apply from the day of its act
    # @start region="a-day-apart-from-the-act"
    The sidenote says from when a change applies if it does not apply from the day from which the
    whole act applies. This is so for a change that applies from a different day, from more than one
    day, or from a day that a clause sets. A change of a directive that is only in force has no such
    day.
    # @end

    Example: A part of the act applies from a different day
      Given the comparison of the texts of 2015/1998 of 22 March 2026 and of 1 October 2026
      And Cellar dates the change of 2026/449 at the occurrence from 1 October 2026
      When the reader asks from when the change of 2026/449 applies
      Then the change applies from a different day than its act

    Example: The change applies from the day of the act
      Given the comparison of the texts of 2015/1998 of 1 July 2021 and of 31 December 2021
      When the reader asks from when the change of 2019/1583 applies
      Then the change applies from no day apart from its act

    Example: The change applies from more than one day
      Given the comparison of the texts of 2015/1998 of 1 July 2021 and of 31 December 2021
      And Cellar dates the change of 2019/103 at the occurrence from 1 February 2019
      When the reader asks from when the change of 2019/103 applies
      Then the change applies from more than one day, apart from its act

    Example: A clause sets the day
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      When the reader asks from when the change of 2019/413 applies
      Then the change applies from a day that a clause sets, apart from its act

    Example: A directive that is only in force
      Given the comparison of the texts of Directive 2013/36 of 1 January 2015 and of 13 January 2018
      When the reader asks from when the change of Directive 2015/2366 applies
      Then the change applies from no day apart from its act
