# SPDX-License-Identifier: MIT
Feature: The state on a day
  The legal state of an act, or of one change that an amending act makes, on a day. It is one of
  these states:
  - not yet in force
  - in force and does not apply yet
  - applies
  - applies provisionally
  - applies in part
  - no longer in force
  - not known

  Each state has one rule. On a day, one rule applies and the others do not.

  The rules compare the day with these days:
  - the entry into force of the act, and its end of validity
  - the days from which it can apply. For an act on its own, this is the day for the whole act.
    For a change, the dates of its act and the day that Cellar gives at its place give these days.
    They are one day, more than one day, or no day.
  - for an act on its own, its dates for a part
  - the day from which the whole act applies provisionally, before it enters into force. For a
    change, the day from which the change applies provisionally.

  The act is in force on a day that is not before its entry into force and not after its end of
  validity. An act that applies provisionally is not yet in force before its entry into force.
  If Cellar does not give its entry into force, no day is a day on which it is in force.

  A change is an amendment that changes the words of the English text. These rules use only the
  catalogue: the dates of the acts and their amendments. They do not use the texts of the
  versions.

  Rule: not-yet-in-force · Not yet in force before the entry into force
    # @start region="not-yet-in-force"
    Before the entry into force of the act, the act is not yet in force if it does not apply
    provisionally. This also applies to a change of the act.
    # @end

    Example: An act before its entry into force
      Given the act 2016/679 as Cellar has it
      Then on 1 May 2016, 2016/679 is not yet in force

    Example: An act with parts, before its entry into force
      Given the act 2018/1862 as Cellar has it
      Then on 1 December 2018, 2018/1862 is not yet in force

    Example: A change of an amending act before its entry into force
      Given the act 2018/1862 as Cellar has it
      Then on 1 July 2022, the change of 2022/1190 at article 79 paragraph 7 is not yet in force

    Example: An agreement before the day from which it applies provisionally
      Given the act 22026A00184 as Cellar has it
      Then on 1 April 2026, 22026A00184 is not yet in force

    Example: A change before the day from which it applies provisionally
      Given the act 22002A1230(01) as Cellar has it
      Then Cellar gives 16 December 2004 for the change of 22005A0210(01) at annex III article 17 paragraph 4
      And on 1 June 2004, the change of 22005A0210(01) at annex III article 17 paragraph 4 is not yet in force

    Example: A change of an act that applies provisionally in part, that does not apply provisionally
      Given the act 22002A1230(01) as Cellar has it
      Then Cellar gives 1 November 2005 for the change of 22005A0210(01) at annex VII part A
      And on 1 June 2004, the change of 22005A0210(01) at annex VII part A is not yet in force
      And on 1 November 2005, the change of 22005A0210(01) at annex VII part A applies

  Rule: no-longer-in-force · After the end of validity
    # @start region="no-longer-in-force"
    Cellar gives an end of validity for an act that a later act repealed, or that expired. After
    that day, the act is no longer in force. Only an act on its own has this state. The page names
    the act that repealed it, if Cellar names one.
    # @end

    Example: An act that a later act repealed
      Given the act 185/2010 as Cellar has it
      Then on 14 November 2015, 185/2010 applies
      And on 15 November 2015, 185/2010 is no longer in force
      And 2015/1998 repealed 185/2010

  Rule: applies · On or after the last day from which it can apply
    # @start region="applies"
    The act is in force, and the day is on or after the last day from which it can apply. If it can
    apply from one day, that day is the last day.
    # @end

    Example: An act from its date of application
      Given the act 2016/679 as Cellar has it
      Then on 25 May 2018, 2016/679 applies

    Example: An act with parts, from the day for the whole act
      Given the act 2018/1862 as Cellar has it
      Then 2018/1862 applies from 7 March 2023
      And on 7 March 2023, 2018/1862 applies

    Example: A change, from the day that Cellar gives for its place
      Given the act 2018/1862 as Cellar has it
      Then Cellar gives 1 August 2022 for the change of 2022/1190 at article 79 paragraph 7
      And on 1 August 2022, the change of 2022/1190 at article 79 paragraph 7 applies
      And Cellar gives 15 October 2026 for the change of 2022/1190 at article 24 paragraph 1
      And on 15 October 2026, the change of 2022/1190 at article 24 paragraph 1 applies

    Example: A change of an act that applies from more than one day, from the last of them
      Given the act Directive 2013/36 as Cellar has it
      Then on 1 January 2022, the change of Directive 2019/878 at article 10 applies

    Example: A change with a day for the place that the act cannot apply from
      Given the act Directive 2013/36 as Cellar has it
      Then on 17 January 2025, the change of Directive 2022/2556 at article 85 paragraph 2 applies

  Rule: applies-provisionally · From the day of provisional application until the entry into force
    # @start region="applies-provisionally"
    An act can apply provisionally before it enters into force. For example, an international
    agreement can apply provisionally from a day that a notice in the Official Journal gives.
    From that day until the entry into force, the act applies provisionally. It is not yet in
    force. If Cellar does not give the entry into force, the state has no end.

    An act can apply provisionally in part: from more than one day, or with a date for a part. A
    change applies provisionally from the day that Cellar gives for it, if the act applies
    provisionally from that day. The date can be for the whole act or for a part.
    # @end

    Example: An agreement for which Cellar does not give the entry into force
      Given the act 22026A00184 as Cellar has it
      Then on 1 May 2026, 22026A00184 applies provisionally
      And on 1 June 2026, 22026A00184 applies provisionally

    Example: An agreement until its entry into force
      Given the act 22021A0430(01) as Cellar has it
      Then on 1 March 2021, 22021A0430(01) applies provisionally
      And on 1 May 2021, 22021A0430(01) applies

    Example: A change, from the day that Cellar gives for its place
      Given the act 22002A1230(01) as Cellar has it
      Then Cellar gives 1 May 2004 for the change of 22005A0210(01) at annex I Text
      And on 1 June 2004, the change of 22005A0210(01) at annex I Text applies provisionally
      And Cellar gives 16 December 2004 for the change of 22005A0210(01) at annex III article 17 paragraph 4
      And on 16 December 2004, the change of 22005A0210(01) at annex III article 17 paragraph 4 applies provisionally
      And on 1 November 2005, the change of 22005A0210(01) at annex III article 17 paragraph 4 applies

    Example: A change, from a date for a part from which the act applies provisionally
      Given the act 21999A1204(02) as Cellar has it
      Then Cellar gives 1 July 2013 for the change of 22015A0508(01) at protocol 1 annex IV
      And on 1 June 2013, the change of 22015A0508(01) at protocol 1 annex IV is not yet in force
      And on 1 January 2014, the change of 22015A0508(01) at protocol 1 annex IV applies provisionally
      And on 1 March 2016, the change of 22015A0508(01) at protocol 1 annex IV applies

  @principle:entry-into-force-and-application
  Rule: does-not-apply-yet · In force, before the first day from which it can apply
    # @start region="does-not-apply-yet"
    The act is in force, and the day is before the first day from which it can apply. For an act on
    its own, no date for a part is on or before the day.
    # @end

    Example: An act before its date of application
      Given the act 2016/679 as Cellar has it
      Then on 1 January 2017, 2016/679 is in force and does not apply yet

    Example: A change before the day that Cellar gives for its place
      Given the act 2018/1862 as Cellar has it
      Then Cellar gives 15 October 2026 for the change of 2022/1190 at article 24 paragraph 1
      And on 1 August 2022, the change of 2022/1190 at article 24 paragraph 1 is in force and does not apply yet

    Example: A day for the place that the act cannot apply from
      Given the act Directive 2013/36 as Cellar has it
      Then Cellar gives 16 January 2023 for the change of Directive 2022/2556 at article 85 paragraph 2
      And a provision of Directive 2022/2556 cannot apply from 16 January 2023
      And on 1 February 2023, the change of Directive 2022/2556 at article 85 paragraph 2 is in force and does not apply yet

    Example: A change of an act that applies from more than one day, before the first of them
      Given the act Directive 2013/36 as Cellar has it
      Then a provision of Directive 2019/878 cannot apply from 27 June 2019
      And Cellar gives 27 June 2019 for the change of Directive 2019/878 at article 10
      And on 1 January 2020, the change of Directive 2019/878 at article 10 is in force and does not apply yet

  Rule: applies-in-part · A part applies before the whole act
    # @start region="applies-in-part"
    The act is in force. A date for a part is on or before the day, and the day is before the day
    for the whole act. Only an act on its own has this state.
    # @end

    Example: An act with parts that apply before the whole act
      Given the act 2018/1862 as Cellar has it
      Then 2018/1862 has a date for a part on 28 December 2019
      And 2018/1862 applies from 7 March 2023
      And on 1 August 2022, 2018/1862 applies in part

  @principle:no-guess
  Rule: not-known · The viewer does not know the state
    # @start region="not-known"
    The act is in force, and the data does not tell if it applies. The viewer does not know the
    state, and says so. This applies in each of these cases:
    - The data gives no day from which it can apply. For example, a clause sets the day by an
      event.
    - The day is on or after the first day from which it can apply, and before the last.
    - A clause sets one more day that Cellar does not give, and the day is on or after the first
      day.

    A change of an act that applies provisionally in part has this state also if the data does
    not tell if the change applies provisionally. The state starts on the first day from which the
    act applies provisionally, before the act is in force.

    The viewer does not give a state that it must guess.
    # @end

    Example: An act with a part that applies, and no day for the whole act
      Given the act 767/2008 as Cellar has it
      Then 767/2008 has a date for a part on 2 September 2008
      And the date of application of 767/2008 is a placeholder
      And on 1 January 2012, 767/2008 has a state that is not known

    Example: A clause sets the day by an event
      Given the act 2018/1862 as Cellar has it
      Then the date of application of 2021/1133 is a placeholder
      And Cellar gives no day for the change of 2021/1133 at article 18a
      And on 1 September 2021, the change of 2021/1133 at article 18a has a state that is not known

    Example: A change of an act that applies from more than one day, between the first and the last
      Given the act Directive 2013/36 as Cellar has it
      Then on 1 January 2021, the change of Directive 2019/878 at article 10 has a state that is not known

    Example: A clause sets one more day that Cellar does not give
      Given the act 767/2008 as Cellar has it
      Then 2021/1134 applies from more than one day: 2 August 2021, 3 August 2022 and 3 August 2023
      And a clause of 2021/1134 sets one more day that Cellar does not give
      And Cellar gives no day for the change of 2021/1134 at article 29
      And on 1 January 2024, the change of 2021/1134 at article 29 has a state that is not known

    Example: A change of an act that applies provisionally in part, with no day for its place
      Given the act 22014A0611(01) as Cellar has it
      Then 22014A0611(01) applies provisionally from 12 April 2014
      And 22014A0611(01) has a date for a part on 1 August 2014
      And 22014A0611(01) enters into force on 19 February 2025
      And on 1 April 2014, a change of 22014A0611(01) for which Cellar gives no day is not yet in force
      And on 12 April 2014, a change of 22014A0611(01) for which Cellar gives no day has a state that is not known
      And on 19 February 2025, a change of 22014A0611(01) for which Cellar gives no day applies

  Rule: the-state-of-an-amending-act · The state of an amending act on a day
    # @start region="the-state-of-an-amending-act"
    The state of an amending act comes from the states of its changes. Before its entry into force,
    it is not yet in force. It applies if each change applies. It does not apply yet if each change
    does not apply yet. It applies in part if a change applies and a change does not apply yet. In
    each other mix, the state of the act is not known.

    A change that applies provisionally is a change that applies. The act applies provisionally if
    each change that applies applies provisionally.
    # @end

    Example: An act before its entry into force
      Given the act 2018/1862 as Cellar has it
      When the reader asks for the state of 2022/1190 on 1 July 2022
      Then as a whole it is not yet in force

    Example: Each change applies
      Given the act 2015/1998 as Cellar has it
      When the reader asks for the state of 2017/815 on 1 January 2018
      Then 62 of its changes apply, 0 do not apply yet and 0 have a state that is not known
      And as a whole it applies

    Example: No change applies yet
      Given the act 767/2008 as Cellar has it
      When the reader asks for the state of 2024/1356 on 1 January 2025
      Then 0 of its changes apply, 2 do not apply yet and 0 have a state that is not known
      And as a whole it is in force and does not apply yet

    Example: A change applies, and the others do not apply yet
      Given the act 2018/1862 as Cellar has it
      When the reader asks for the state of 2022/1190 on 1 August 2022
      Then 1 of its changes apply, 18 do not apply yet and 0 have a state that is not known
      And as a whole it applies in part

    Example: Changes that apply, and changes with a state that is not known
      Given the act 767/2008 as Cellar has it
      When the reader asks for the state of 2021/1134 on 1 January 2024
      Then 34 of its changes apply, 0 do not apply yet and 126 have a state that is not known
      And as a whole it has a state that is not known

    Example: Before its entry into force, a change applies provisionally and the others do not
      Given the act 22002A1230(01) as Cellar has it
      When the reader asks for the state of 22005A0210(01) on 1 June 2004
      Then 1 of its changes apply, 0 do not apply yet and 0 have a state that is not known
      And as a whole it is not yet in force

  # The decisions of the viewer

  Rule: an-act-with-no-changed-place-is-one-change · An act with no changed place is one change
    # @start region="an-act-with-no-changed-place-is-one-change"
    An act for which Cellar lists no changed place counts as one change, with the state of the
    whole act.
    # @end

    Example: An act that applies provisionally, for which Cellar lists no changed place
      Given the act 22026A00184 as Cellar has it
      Then Cellar lists no changed place for 22026A00184
      When the reader asks for the state of 22026A00184 on 1 June 2026
      Then 1 of its changes apply, 0 do not apply yet and 0 have a state that is not known
      And as a whole it applies provisionally

    Example: An act for which Cellar lists no changed place
      Given the act 917/2004 as Cellar has it
      Then Cellar lists no changed place for 2015/1366
      When the reader asks for the state of 2015/1366 on 1 September 2015
      Then 1 of its changes apply, 0 do not apply yet and 0 have a state that is not known
      And as a whole it applies

  Rule: only-an-act-on-its-own-ends · Only an act on its own has an end and a day for the whole act
    # @start region="only-an-act-on-its-own-ends"
    Only an act on its own has an end of validity, the acts that repealed it, and a day for the
    whole act. One change that an amending act makes has none of them.
    # @end

    Example: A change after the end of validity of the act
      Given the act 185/2010 as Cellar has it
      Then on 15 November 2015, 185/2010 is no longer in force
      And on 15 November 2015, a change of 2015/187 for which Cellar gives no day applies

    Example: A change of an amending act that has a day for the whole act
      Given the act 2018/1862 as Cellar has it
      Then 2022/1190 has a date for a part on 1 August 2022
      And 2022/1190 applies from 15 October 2026
      And on 1 August 2022, a change of 2022/1190 for which Cellar gives no day has a state that is not known

  # Cellar has a placeholder for a day that a clause sets by an event, or leaves to a later act.
  @principle:entry-into-force-and-application
  Rule: one-more-day · A date with no day is one more day
    # @start region="one-more-day"
    A date of the act that has no day is one more day from which a part of the act can apply.
    Cellar does not give that day. An entry into force with no day is not such a day.
    # @end

    Example: A date of application with no day
      Given the act 767/2008 as Cellar has it
      Then the date of application of 2021/1134 is a placeholder
      And a clause of 2021/1134 sets one more day that Cellar does not give

    Example: An entry into force with no day
      Given the act 22026A00184 as Cellar has it
      Then the entry into force of 22026A00184 is a placeholder
      But no clause of 22026A00184 sets one more day that Cellar does not give

  @principle:entry-into-force-and-application
  Rule: the-earliest-entry-into-force · The entry into force is the earliest that has a day
    # @start region="the-earliest-entry-into-force"
    The entry into force of an act is the earliest of its dates of entry into force that has a
    day. If none of them has a day, Cellar does not give the entry into force.
    # @end

    Example: An act with two dates of entry into force
      Given the act 767/2008 as Cellar has it
      Then Cellar gives the entry into force of 610/2013 on 19 July 2013 and 18 October 2013
      And on 18 July 2013, a change of 610/2013 for which Cellar gives no day is not yet in force
      And on 19 July 2013, a change of 610/2013 for which Cellar gives no day has a state that is not known

    Example: An entry into force with no day
      Given the act 22026A00184 as Cellar has it
      Then the entry into force of 22026A00184 is a placeholder
      And on 1 June 2026, 22026A00184 applies provisionally

  @principle:entry-into-force-and-application
  Rule: the-first-and-the-last-day · The first and the last day from which it can apply
    # @start region="the-first-and-the-last-day"
    An act on its own can have a day for the whole act. Then that day is the first and the last day
    from which it can apply. A part applies from its first date for a part before that day. In other
    cases, the first case that applies gives the days:
    1. It applies from one day. That day is the first and the last day, also if a clause sets one
       more day that Cellar does not give.
    2. It applies from more than one day. The first of them is the first day. The last of them is
       the last day, if no clause sets one more day that Cellar does not give.
    3. It has no first and no last day.
    # @end

    Example: An act on its own with a day for the whole act
      Given the act 2018/1862 as Cellar has it
      Then 2018/1862 applies from 7 March 2023
      And 2018/1862 has a date for a part on 27 December 2018
      And on 27 December 2018, 2018/1862 applies in part
      And on 7 March 2023, 2018/1862 applies

    Example: An act on its own with no day for the whole act
      Given the act 767/2008 as Cellar has it
      Then the date of application of 767/2008 is a placeholder
      And on 1 January 2012, 767/2008 has a state that is not known

    Example: Case 1: one day, and a clause sets one more day
      Given the act 767/2008 as Cellar has it
      Then a clause of 2021/1134 sets one more day that Cellar does not give
      And Cellar gives 2 August 2021 for the change of 2021/1134 at article 45
      And on 2 August 2021, the change of 2021/1134 at article 45 applies

    Example: Case 2: more than one day
      Given the act Directive 2013/36 as Cellar has it
      Then on 1 January 2020, the change of Directive 2019/878 at article 10 is in force and does not apply yet
      And on 1 January 2022, the change of Directive 2019/878 at article 10 applies

    Example: Case 2: more than one day, and a clause sets one more day
      Given the act 767/2008 as Cellar has it
      Then 2021/1134 applies from more than one day: 2 August 2021, 3 August 2022 and 3 August 2023
      And a clause of 2021/1134 sets one more day that Cellar does not give
      And on 1 January 2024, the change of 2021/1134 at article 29 has a state that is not known

    Example: Case 3: a directive that is only in force from its entry into force
      Given the act Directive 1976/207 as Cellar has it
      Then on 1 January 2003, a change of Directive 2002/73 for which Cellar gives no day has a state that is not known

    Example: Case 3: an act that Cellar has no dates of
      Given the act 881/2004 as Cellar has it
      Then Cellar has no dates of 1335/2008
      And on 1 January 2009, a change of 1335/2008 for which Cellar gives no day has a state that is not known

  @principle:entry-into-force-and-application
  Rule: the-day-of-provisional-application · The day from which it applies provisionally
    # @start region="the-day-of-provisional-application"
    An act on its own applies provisionally from the first of its dates of provisional application
    for the whole act. A date of provisional application for a part does not give that day.

    A change applies provisionally from the day that Cellar gives for it, if a date of provisional
    application of the act is on that day. That date can be for the whole act or for a part.
    # @end

    Example: An act on its own with a date of provisional application for the whole act
      Given the act 22026A00184 as Cellar has it
      Then 22026A00184 applies provisionally from 1 May 2026
      And on 1 May 2026, 22026A00184 applies provisionally

    Example: An act on its own with two dates of provisional application for the whole act
      Given the act 22005A0210(01) as Cellar has it
      Then 22005A0210(01) applies provisionally from 1 May 2004

    Example: An act on its own with a date of provisional application for a part only
      Given the act 22002A1230(01) as Cellar has it
      Then a part of 22002A1230(01) applies provisionally from 1 February 2003
      And on 1 March 2003, 22002A1230(01) is not yet in force

    Example: A change, from a date for the whole act
      Given the act 22002A1230(01) as Cellar has it
      Then 22005A0210(01) applies provisionally from 16 December 2004
      And Cellar gives 16 December 2004 for the change of 22005A0210(01) at annex III article 17 paragraph 4
      And on 16 December 2004, the change of 22005A0210(01) at annex III article 17 paragraph 4 applies provisionally

    Example: A change, from a date for a part
      Given the act 21999A1204(02) as Cellar has it
      Then a part of 22015A0508(01) applies provisionally from 1 July 2013
      And Cellar gives 1 July 2013 for the change of 22015A0508(01) at protocol 1 annex IV
      And on 1 July 2013, the change of 22015A0508(01) at protocol 1 annex IV applies provisionally

    Example: A change on a day that is not a date of provisional application
      Given the act 22002A1230(01) as Cellar has it
      Then Cellar gives 1 November 2005 for the change of 22005A0210(01) at annex VII part A
      And on 1 June 2004, the change of 22005A0210(01) at annex VII part A is not yet in force

  @principle:entry-into-force-and-application
  @principle:no-guess
  Rule: provisional-in-part · The data does not tell if a change applies provisionally
    # @start region="provisional-in-part"
    Cellar can give no one day for a change of an act that has a date of provisional application.
    Then the data does not tell if the change applies provisionally. The first date of provisional
    application of the act is the first day from which the act applies provisionally.
    # @end

    Example: A change with no day, of an act with dates of provisional application
      Given the act 22014A0611(01) as Cellar has it
      Then 22014A0611(01) applies provisionally from 12 April 2014
      And a part of 22014A0611(01) applies provisionally from 1 August 2014
      And on 11 April 2014, a change of 22014A0611(01) for which Cellar gives no day is not yet in force
      And on 12 April 2014, a change of 22014A0611(01) for which Cellar gives no day has a state that is not known

    Example: A change with one day, of an act with dates of provisional application
      Given the act 22002A1230(01) as Cellar has it
      Then 22005A0210(01) applies provisionally from 1 May 2004
      And Cellar gives 1 November 2005 for the change of 22005A0210(01) at annex VII part A
      And on 1 June 2004, the change of 22005A0210(01) at annex VII part A is not yet in force
