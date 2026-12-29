# SPDX-License-Identifier: MIT
Feature: When an act applies
  When an act, or a provision of it, applies. These rules read the dates that Cellar types for
  each act: the dates of the act itself, of the acts that its versions include, and of the acts
  that amend it. Each date has these properties:
  - its type: the entry into force, the application, or the day from which the Member States apply
    a directive
  - the clause that sets it

  A date can be for a part of the act only.

  Some rules tell how the viewer reads Cellar's codes. The other rules are decisions of the viewer.

  # How the viewer reads Cellar's dates

  @principle:no-guess
  Rule: a-placeholder-is-no-day · A placeholder for a day is no day
    # @start region="a-placeholder-is-no-day"
    Cellar writes a day that it does not know as a placeholder: a day before 1900. A placeholder is
    no day. The clause of the date tells which provision sets the day.
    # @end

    Example: A placeholder for the date of application
      Given the act 2015/1998 as Cellar has it
      Then the date of application of 2019/413 is a placeholder
      And a change of 2019/413 applies from a day that Article 3 of 2019/413 sets

  @principle:the-codes-of-cellar
  Rule: the-type-of-a-date · Cellar's code for a date tells its type
    # @start region="the-type-of-a-date"
    The code that Cellar gives a date tells its type:
    - EV: the act enters into force on the day.
    - MA or APPLICATION: the act applies from the day.
    - /PART after the code: the date is for a part of the act only.
    - /PROV after the code: the act applies provisionally from the day, before it enters into
      force.

    Cellar's comment on the date can start with the code and /PART or /PROV. This has the same
    meaning as /PART or /PROV after the code.
    # @end

    Example: The entry into force and the application
      Given the act 2016/679 as Cellar has it
      Then 2016/679 enters into force on 24 May 2016
      And 2016/679 has a date of application on 25 May 2018

    Example: A date for a part
      Given the act 2015/1998 as Cellar has it
      Then 2021/255 has a date for a part on 15 March 2021

    Example: A date of provisional application
      Given the act 22026A00184 as Cellar has it
      Then 22026A00184 applies provisionally from 1 May 2026
      And 22026A00184 has no date for a part

    Example: A part that applies provisionally, with the code in the comment
      Given the act 21999A1204(02) as Cellar has it
      Then a part of 22015A0508(01) applies provisionally from 1 July 2013

    Example: A date with the code APPLICATION
      Given the act 2017/894 as Cellar has it
      Then 2017/894 enters into force on 14 June 2017
      And 2017/894 has a date of application on 1 January 2018
      And 2017/894 applies from 1 January 2018

  @principle:the-codes-of-cellar
  Rule: what-sets-a-date · The comment on a date tells what sets the date
    # @start region="what-sets-a-date"
    Cellar's comment on a date tells what sets the date:
    - DATPUB or DATNOT: the day that the date counts from, the publication or the notification of
      the act. A number after it is the number of days after that day.
    - ART and a number: an article. ANN: an annex. The number of an annex is in digits or in Roman
      numerals.
    - ET and a number: one more provision of the same type.
    - A dash and a number: one more provision of the same type.
    - ET and a CELEX number: a later act.
    - V: "see". It does not change what sets the date.
    # @end

    Example: Days after the publication
      Given the act 2016/679 as Cellar has it
      Then the date of 2016/679 on 24 May 2016 is 20 days after its publication
      And "Article 99" sets a date of 2016/679

    Example: The day of the notification
      Given the act Directive 1976/207 as Cellar has it
      Then the date of Directive 1976/207 on 12 February 1976 is on the day of its notification

    Example: One more provision of the same type
      Given the act 767/2008 as Cellar has it
      Then "Article 51.2 and Article 48.1" set a date of 767/2008

    Example: An annex with a number in Roman numerals
      Given the act 767/2008 as Cellar has it
      Then a date of 610/2013 names "Annex I"

    Example: Provisions that Cellar separates with dashes
      Given the act 767/2008 as Cellar has it
      Then a date of 610/2013 names "Annex II"
      And a date of 610/2013 names "Article 3"

  # Cellar's comment on an end of validity marks an end for a part with a code of the authority
  # table fd_330: FIN/VAL/PART ("Partial end of validity") or REMPLPART ("Partial replacement").
  @principle:entry-into-force-and-application
  Rule: an-end-for-a-part · An end of validity for a part is not the end of an act in force
    # @start region="an-end-for-a-part"
    An end of validity for a part is not the end of an act that Cellar says is in force.
    # @end

    # Cellar gives three ends with FIN/VAL/PART: 29 July 1976, 1 January 1997 and 31 December 2005.
    Example: An act in force with ends for a part
      Given the act Directive 1973/358 as Cellar has it
      Then Cellar says that Directive 1973/358 is in force
      And Directive 1973/358 has no end of validity

    # Cellar gives the end 21 May 2024 with REMPLPART: Directive 2024/1260 replaces a part.
    Example: An act in force with an end for a replaced part
      Given the act Decision 2007/845 as Cellar has it
      Then Cellar says that Decision 2007/845 is in force
      And Decision 2007/845 has no end of validity

  # The decisions of the viewer

  # A directive with only its entry into force: the Member States apply it through their own
  # measures.
  @principle:entry-into-force-and-application
  Rule: whole-act-applies-from · The day from which a whole act applies
    # @start region="whole-act-applies-from"
    An act applies from its date of application, or of taking effect, that is not for a part. If it
    has none, a directive applies from the day from which the Member States apply it, if Cellar
    gives one such day. If it has none, an act that is not a directive applies from its entry into
    force. A directive with only its entry into force has no such day, and its entry into force is
    not a date of its application. If Cellar has a placeholder for the date, the act has no such
    day.
    # @end

    Example: An act with a date of application for the whole act
      Given the act 2016/679 as Cellar has it
      Then 2016/679 enters into force on 24 May 2016
      And 2016/679 applies from 25 May 2018

    Example: A directive that the Member States apply from one day
      Given the act Directive 2013/36 as Cellar has it
      Then the Member States apply Directive 2022/2556 from 17 January 2025
      And Directive 2022/2556 applies from 17 January 2025

    Example: A directive that the Member States apply from more than one day
      Given the act Directive 2013/36 as Cellar has it
      Then the Member States apply Directive 2019/878 from 29 December 2020, 28 June 2021 and 1 January 2022
      And Directive 2019/878 has no day from which the whole act applies

    Example: An act that is not a directive, with only its entry into force
      Given the act 2015/1998 as Cellar has it
      Then the only date of 2017/837 is its entry into force, on 7 June 2017
      And 2017/837 applies from 7 June 2017

    Example: A directive with only its entry into force
      Given the act Directive 2013/36 as Cellar has it
      Then the only date of Directive 2015/2366 is its entry into force, on 12 January 2016
      And Directive 2015/2366 has no day from which the whole act applies
      And no date of Directive 2015/2366 tells from which day the whole act applies

    Example: A placeholder for the date of application
      Given the act 2015/1998 as Cellar has it
      Then the date of application of 2019/413 is a placeholder
      And 2019/413 has no day from which the whole act applies

  @principle:entry-into-force-and-application
  Rule: date-for-a-part · A date for a part does not move the whole act
    # @start region="date-for-a-part"
    A date for a part is an exception for that part only. The whole act applies from its own date.
    # @end

    Example: An act with points that apply later than its entry into force
      Given the act 2015/1998 as Cellar has it
      Then 2021/255 has a date for a part on 1 July 2021
      And 2021/255 applies from 11 March 2021

    Example: An act with dates for parts before its date of application
      Given the act 2018/1862 as Cellar has it
      Then 2018/1862 has a date for a part on 28 December 2019
      And 2018/1862 applies from 7 March 2023

  @principle:entry-into-force-and-application
  Rule: a-day-the-act-can-apply-from · A provision applies only from a day that the act can apply from
    # @start region="a-day-the-act-can-apply-from"
    The act can apply from a day if the day is one of the dates of the act. The entry into force
    alone does not count if the whole act applies from a different day. It also does not count if
    the whole act applies from a day that Cellar does not give.

    The entry into force counts if the act applies provisionally in part. The provisions that do
    not apply provisionally apply from the entry into force.
    # @end

    Example: One of the act's dates
      Given the act 2015/1998 as Cellar has it
      Then a provision of 2021/255 can apply from 1 July 2021
      And a provision of 2021/255 can apply from 11 March 2021
      But a provision of 2021/255 cannot apply from 1 January 2022

    Example: Only the entry into force, and the whole act applies from a different day
      Given the act 2015/1998 as Cellar has it
      Then 2015/1998 enters into force on 15 November 2015
      And 2015/1998 applies from 1 February 2016
      But a provision of 2015/1998 cannot apply from 15 November 2015

    Example: Only the entry into force, and the whole act applies from a day that Cellar does not give
      Given the act 2015/1998 as Cellar has it
      Then 2019/413 enters into force on 16 March 2019
      But a provision of 2019/413 cannot apply from 16 March 2019

    Example: The entry into force of an act that applies provisionally in part
      Given the act 22002A1230(01) as Cellar has it
      Then 22005A0210(01) enters into force on 1 November 2005
      And a provision of 22005A0210(01) can apply from 1 November 2005

    Example: A provision that does not apply provisionally, from the entry into force
      Given the act 22002A1230(01) as Cellar has it
      Then 22005A0210(01) enters into force on 1 November 2005
      And Cellar gives 1 November 2005 for the change of 22005A0210(01) at annex VII part A
      And on 1 November 2005, the change of 22005A0210(01) at annex VII part A applies

  @principle:the-codes-of-cellar
  Rule: a-day-the-member-states-apply-a-directive · The days of transposition that are dates of the directive
    # @start region="a-day-the-member-states-apply-a-directive"
    Cellar gives the days of transposition of a directive with a code that tells what the Member
    States do by the day:
    - APPLICATION: they apply their measures from the day. The day is a date of the directive.
    - ADOPTION: they adopt their measures by the day. The day is not a date of the directive.
    - No such code: Cellar does not tell. The day is not a date of the directive.
    # @end

    Example: Days from which the Member States apply a directive
      Given the act Directive 2013/36 as Cellar has it
      Then the Member States apply Directive 2019/2034 from 26 March 2020 and 26 June 2021

    Example: A day by which the Member States adopt their measures
      Given the act Directive 2013/36 as Cellar has it
      Then Directive 2018/843 has no date on 10 January 2020

    Example: A day without a code
      Given the act Directive 2013/36 as Cellar has it
      Then the only date of Directive 2015/2366 is its entry into force, on 12 January 2016

  # Different corrected days: nothing tells which day is the day of the amendments.
  Rule: a-corrected-date-moves-its-amendments · The amendments of an act move with its corrected date
    # @start region="a-corrected-date-moves-its-amendments"
    The check against the text can correct a date of an act. Then the amendments of the act that
    Cellar dates from the day of that date apply from the corrected day. The dates of the act on
    that day can get different corrected days. Then the amendments keep the day of Cellar.
    # @end

    # Cellar gives 6 July 2020 for the entry into force of 2020/910, 1 day after its publication.
    # The Official Journal published it on 1 July 2020, and its Article 5 agrees with the clause.
    Example: One corrected day
      Given the act 2015/1998 as Cellar has it
      Then Cellar dates 10 changes of 2020/910 from 6 July 2020
      And 2020/910 enters into force on 2 July 2020
      And the 10 changes of 2020/910 apply from 2 July 2020

    Example: Different corrected days
      Given Cellar dates the amendments of an act from 6 July 2020
      And the check against the text gives 2 July 2020 and 3 July 2020 for the dates of the act on that day
      Then the amendments apply from 6 July 2020

  Rule: a-later-act-amended-or-set-the-date · Dates that a later act amended or set are current
    # @start region="a-later-act-amended-or-set-the-date"
    Cellar updates the dates of an act in two cases:
    - A later act amends them.
    - A later act sets a day that a clause of the act leaves to it.

    The date names that later act. Cellar names the one as it names the other. A later act that
    amends the act of the date amended the date. A later act that does not amend it set the day.
    # @end

    Example: A date for a part that a later act amended
      Given the act 2015/1998 as Cellar has it
      Then 2019/103 has a date for a part on 31 December 2021
      And the date of 2019/103 of 31 December 2021 names 2020/910 as the act that amended it

    Example: The day from which the whole act applies, which a decision set
      Given the act 2018/1862 as Cellar has it
      Then 2018/1862 applies from 7 March 2023
      And the date of 2018/1862 of 7 March 2023 names Decision 2023/201 as the act that set its day

    Example: The day from which the changes of an amending act apply, which a decision set
      Given the act 2018/1862 as Cellar has it
      Then the date of 2022/1190 of 15 October 2026 names Decision 2026/2284 as the act that set its day

  # A directive with only its entry into force: the Member States apply it through their own
  # measures.
  @principle:days-from-cellar
  Rule: date-from-the-act · The date of a change comes from the dates of its act
    # @start region="date-from-the-act"
    The date of a change comes from the dates of its act, not from the text that first has the
    change.

    If Cellar has no dates of the act and the place has one day, the change applies from that day,
    with no clause.

    If Cellar has dates, the first case that applies gives the date:
    1. Cellar has no day of application. A clause sets the day.
    2. The only date is the entry into force. The change applies from it. A directive is only in
       force from it, and the data does not tell from when it applies.
    3. The place has one day that the act can apply from. The change applies from that day.
    4. The act has one day of application, for the whole act. The change applies from it.
    5. In other cases, the change applies from each day of the act's dates.
    # @end

    Example: An act without dates, and a day at the place of its change
      Given the act 881/2004 as Cellar has it
      Then Cellar has no dates of 1335/2008
      And Cellar gives 1 January 2009 for the change of 1335/2008 at article 2
      And the change of 1335/2008 at article 2 applies from 1 January 2009
      And the date of the change of 1335/2008 at article 2 has no clause
      And on 1 January 2009, the change of 1335/2008 at article 2 applies
      But a change of 1335/2008 with the days 1 January 2009 and 2 January 2009 at its place has no day from which it applies

    Example: Case 1: a clause sets the day
      Given the act 2015/1998 as Cellar has it
      Then a change of 2019/413 applies from a day that Article 3 of 2019/413 sets

    Example: Case 2: an act that has only its entry into force
      Given the act 2015/1998 as Cellar has it
      Then a change of 2019/1583 applies from 31 December 2021, its entry into force

    Example: Case 2: a directive that has only its entry into force
      Given the act Directive 1976/207 as Cellar has it
      Then a change of Directive 2002/73 is in force from 5 October 2002, and the data does not say from when it applies

    Example: Case 3: Cellar's day at the place is a day that the act can apply from
      Given the act 2015/1998 as Cellar has it
      And Cellar dates a change of 2026/449 at its place from 1 October 2026
      Then that change applies from 1 October 2026

    Example: Case 4: one day of application for the whole act, before the first version with the act
      Given the act 2015/1998 as Cellar has it
      Then 2017/815 applies from 1 June 2017
      And the first version with 2017/815 is the version of 7 June 2017
      And a change of 2017/815 applies from 1 June 2017

    Example: Case 5: Cellar's day at the place is not a day that the act can apply from
      Given the act 2015/1998 as Cellar has it
      And Cellar dates a change of 2026/449 at its place from 15 May 2026
      Then that change applies from more than one day
        | from            | what                 |
        | 22 March 2026   | its entry into force |
        | 1 October 2026  | a part               |

  @principle:no-guess
  Rule: a-date-checked-against-the-text · A date with a publication anchor that contradicts Cellar
    # @start region="a-date-checked-against-the-text"
    When Cellar's stored date disagrees with the Official Journal publication date plus the days
    in Cellar's comment, only the enacted text settles it:
    - If the text agrees with the clause, the date comes from the clause and Journal.
    - If the text agrees with Cellar's stored date, Cellar's date stays.
    - If the text names a different date or offset, the date comes from the text.
    - If no rule matches or no text is available, keep Cellar's date and mark it as "not confirmed".
    # @end

    # The entry into force of 2015/1998: the Official Journal published it on 14 November 2015.
    Example: Cellar's date agrees with the publication and the clause
      Given Cellar gives 15 November 2015 for 1 day after publication on 14 November 2015
      Then the date stays 15 November 2015 from cellar, and the viewer does not read the enacted text

    Example: Text agrees with the publication clause
      Given Cellar gives 6 July 2020 for 1 day after publication on 1 July 2020
      And the enacted text gives 1 day after publication
      Then the resolved date is 2 July 2020 from clause_and_journal

    Example: Text agrees with Cellar's stored date, and the offset in Cellar's comment is incorrect
      Given Cellar gives 14 June 2018 for 20 days after publication on 13 June 2018
      And the enacted text gives 1 day after publication
      Then the resolved date is 14 June 2018 from cellar

    Example: Text gives a fixed retroactive date, not a number of days after publication
      Given Cellar gives 18 February 2017 for 0 days after publication on 1 December 2017
      And the enacted text gives the fixed date 18 February 2017
      Then the resolved date is 18 February 2017 from cellar

    Example: Text names a fixed date that is different from the date of Cellar and of the clause
      Given Cellar gives 6 July 2020 for 1 day after publication on 1 July 2020
      And the enacted text gives the fixed date 3 July 2020
      Then the resolved date is 3 July 2020 from text

    Example: Text gives no known rule or is unavailable
      Given Cellar gives 28 July 2017 for 20 days after publication on 13 July 2017
      And the enacted text gives no known rule
      Then the resolved date is 28 July 2017 from not_confirmed
