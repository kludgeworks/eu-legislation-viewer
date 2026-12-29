# SPDX-License-Identifier: MIT
Feature: The text and the law on a day
  Where the text that a reader gets on a day is not the law on that day, and why. The text is always
  a version of the act, unchanged. Where the text and the law are different, the act has a
  divergence. A divergence is one of these:
  - a pending amendment: the act applies, but the text does not include it
  - a prospective amendment: the text includes it, but it does not apply yet
  - an undated pending amendment: the act is in force, the text does not include it, and Cellar
    does not give the day from which it applies

  The changes are those to the English text. The texts are those that the converter has a sample of:
  the viewer makes no text of a version without a sample.

  @principle:one-version-unchanged
  Rule: the-text-of-a-day-is-a-version · The text of a day is a version, unchanged
    # @start region="the-text-of-a-day-is-a-version"
    For a day, the reader gets the newest version that starts on or before it. This also applies
    after a later act repeals the act: the reader gets its last version. Before the first version of
    the act, the reader gets no version.
    # @end

    Example: A day between two versions, and a day before the act
      Given the act 2015/1998 as Cellar has it
      Then on 3 June 2017, the reader gets the version of 29 February 2016
      And on 7 June 2017, the reader gets the version of 7 June 2017
      And on 1 January 2015, the reader gets no version

    Example: An act that a later act repealed
      Given the act 185/2010 as Cellar has it
      Then on 1 January 2020, the reader gets the version of 1 February 2016

  @principle:where-a-change-shows
  Rule: the-version-date-of-a-change · The place date and the version date of a change
    # @start region="the-version-date-of-a-change"
    The place date is the day that Cellar gives for the changed place. The version date is the first
    day of the first version with a text that newly tags the place with the amending act. An
    occurrence tags the place if it is the occurrence of the place, or an occurrence in it. A
    deleted provision that the text keeps at the place also tags the place with the act that deleted
    it. If no version tags the place so, the first version that tags an occurrence around it gives
    the version date.
    # @end

    Example: A place that the text tags before Cellar's day
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar gives 12 October 2025 for the change of 2017/2226 at article 10 paragraph 1 point (da)
      And 2017/2226 is a prospective amendment from the version of 29 December 2017, until it applies on 12 October 2025
      And its divergence is at article 10 paragraph 1 point (da)

    Example: A provision that an act deletes, which the text keeps as deleted before the deletion applies
      Given the act 2018/1862 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar gives 15 October 2026 for the change of 2022/1190 at article 48 paragraph 9
      And 2022/1190 is a prospective amendment from the version of 1 August 2022, until it applies on 15 October 2026
      And its divergence is at article 48 paragraph 9

    Example: A place that the text tags only at a point in it
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar gives 5 April 2010 for the change of 810/2009 at article 18.4
      And the text of 5 April 2010 does not tag article 18.4 with 810/2009
      And the text of 5 April 2010 tags article 18.4 point (c) with 810/2009
      And the version date of the change of 810/2009 at article 18.4 is 5 April 2010

    Example: A paragraph that no text tags, in an article that the act inserted
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar gives 2 August 2021 for the change of 2021/1134 at article 5a paragraph 3
      And the text of 3 August 2021 does not tag article 5a paragraph 3 with 2021/1134
      And the text of 3 August 2021 tags article 5a with 2021/1134
      And the version date of the change of 2021/1134 at article 5a paragraph 3 is 3 August 2021

  @principle:entry-into-force-and-application
  Rule: a-place-date-the-act-can-apply-from · A place date counts only if the act can apply from it
    # @start region="a-place-date-the-act-can-apply-from"
    A place date counts if the act can apply from it: it is one of the dates of the act. A place
    date does not count in these conditions:
    - It is only the entry into force of the act, and the whole act applies from a different day.
    - It is not a date of the act.
    # @end

    Example: A place date that is a date of the act
      Given the act 2015/1998 as Cellar has it
      Then Cellar gives 1 June 2017 for the change of 2017/815 at annex point 4.1.3.1
      And 2017/815 applies from 1 June 2017
      And a provision of 2017/815 can apply from 1 June 2017

    Example: A place date that is only the entry into force
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar gives 11 January 2016 for the change of 2015/2426 at annex chapter 4 APP 4-B
      And a provision of 2015/2426 cannot apply from 11 January 2016
      And 2015/2426 applies from 29 February 2016
      And 2015/2426 makes no divergence

    Example: A place date that is not a date of the act
      Given the act 2015/1998 as Cellar has it
      Then Cellar gives 31 December 2020 for the change of 2019/1583 at annex point 11.1.2
      And a provision of 2019/1583 cannot apply from 31 December 2020

  @principle:where-the-text-is-not-the-law
  Rule: the-text-agrees-with-the-law · When the text agrees with the law
    # @start region="the-text-agrees-with-the-law"
    The text agrees with the law at a place if the place date counts and is the version date. The
    version date stays if the place date does not count.
    # @end

    Example: A place date that is the version date
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar gives 5 April 2010 for the change of 810/2009 at article 12.2
      And 810/2009 makes no divergence

    Example: A place date that does not count, and the version date stays
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar gives 11 January 2016 for the change of 2015/2426 at annex chapter 4 APP 4-B
      And a provision of 2015/2426 cannot apply from 11 January 2016
      And the text of 29 February 2016 tags annex chapter 4 APP 4-B with 2015/2426
      And 2015/2426 makes no divergence

    Example: Two places of an act that apply from the day of the version that tags them
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar gives 29 December 2017 for the change of 2017/2226 at chapter III article 17a
      And 2017/2226 is a prospective amendment from the version of 29 December 2017, until it applies on 12 October 2025
      But its divergence is not at chapter III article 17a
      And its divergence is not at article 26 paragraph 3a
      And its divergence is at 14 places

  @principle:where-the-text-is-not-the-law
  Rule: pending-amendment · A pending amendment
    # @start region="pending-amendment"
    A place date before the version date makes a pending amendment. From the place date to the day
    before the version date, the text and the law are different. The same applies to a provision
    that the act adds, also if the version before the version date does not have it.
    # @end

    Example: An act that applies before the first version that includes it
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar gives 1 June 2017 for the change of 2017/815 at annex point 4.1.3.1
      And 2017/815 is a pending amendment from 1 June 2017, until the version of 7 June 2017 includes it
      And its divergence is at annex point 4.1.3.1
      And its divergence is at 62 places
      And on 31 May 2017, 2017/815 does not make the text and the law different
      And on 1 June 2017, 2017/815 makes the text and the law different
      And on 6 June 2017, 2017/815 makes the text and the law different
      And on 7 June 2017, 2017/815 does not make the text and the law different

    Example: A point that an act inserts
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar gives 1 June 2017 for the change of 2017/815 at annex point 4.1.3.4
      And the text of 29 February 2016 does not have the place of the change of 2017/815 at annex point 4.1.3.4
      And 2017/815 is a pending amendment from 1 June 2017, until the version of 7 June 2017 includes it
      And its divergence is at annex point 4.1.3.4

  @principle:where-the-text-is-not-the-law
  Rule: prospective-amendment · A prospective amendment
    # @start region="prospective-amendment"
    A place date after the version date makes a prospective amendment. From the version date to the
    day before the place date, the text and the law are different.
    # @end

    Example: A version that includes 14 places of an act years before they apply
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then 2017/2226 is a prospective amendment from the version of 29 December 2017, until it applies on 12 October 2025
      And its divergence is at 14 places
      And on 28 December 2017, 2017/2226 does not make the text and the law different
      And on 29 December 2017, 2017/2226 makes the text and the law different
      And on 11 October 2025, 2017/2226 makes the text and the law different
      And on 12 October 2025, 2017/2226 does not make the text and the law different

  @principle:where-the-text-is-not-the-law
  Rule: deferred-application-of-the-act · The act itself is in force and does not apply yet
    # @start region="deferred-application-of-the-act"
    The deferred application of an act is a state of the act, not a divergence. In this period,
    the whole text of the act does not apply yet:
    - It starts on the entry into force of the act, or on its first version if that day is later.
    - It ends on the day before the whole act applies.

    Before its entry into force, the act is not yet in force, so it has no deferred application.
    # @end

    Example: An act in force two years before it applies
      Given the act 2016/679 as Cellar has it
      Then on 1 May 2016, the act has no deferred application
      And on 4 May 2016, the act has no deferred application
      And on 24 May 2016, the act has a deferred application: it applies in full from 25 May 2018
      And on 1 January 2017, the act has a deferred application: it applies in full from 25 May 2018
      And on 25 May 2018, the act has no deferred application

    # Cellar gives only the entry into force of 2020/466, 1 April 2020.
    Example: An act that applies from its entry into force
      Given the act 2020/466 as Cellar has it
      Then on 1 April 2020, the act has no deferred application
      And on 1 January 2025, the act has no deferred application

  Rule: an-act-compared-as-a-whole · An act compared as a whole
    # @start region="an-act-compared-as-a-whole"
    The viewer can compare an act as a whole. It does this if no provision of the act gives an
    answer. It compares the day from which the whole act applies with the first version that
    includes the act. A provision gives no answer if the viewer made no text of a version before the
    answer. Without the texts, no provision gives an answer.
    # @end

    Example: An act with provisions that give no answer, because the viewer did not make a text
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then 2021/255 applies from 11 March 2021
      And 2021/255 is a pending amendment from 11 March 2021, until the version of 15 March 2021 includes it
      And its divergence is at no place

    Example: An act without the texts
      Given the act 2015/1998 as Cellar has it
      Then 2017/815 is a pending amendment from 1 June 2017, until the version of 7 June 2017 includes it
      And its divergence is at no place

  @principle:where-the-text-is-not-the-law
  @principle:no-guess
  Rule: undated-pending-amendment · An undated pending amendment
    # @start region="undated-pending-amendment"
    An act is an undated pending amendment from its entry into force if these conditions are
    correct:
    - The act is in force.
    - No version includes the act.
    - Cellar does not give the day from which the act applies.

    The text of each day from the entry into force can be without the act. The viewer can tell this
    only after it makes the text of each version. Before that, it cannot tell that no version
    includes the act. If a version includes the act, the version date stays.
    # @end

    Example: An act for which a clause sets the day of application
      Given the act 2018/1862 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the date of application of 2021/1133 is a placeholder
      And 2021/1133 is an undated pending amendment from 2 August 2021
      And its divergence is at article 50a
      And its divergence is at article 18a
      And its divergence is at article 44 paragraph 1 point (g)
      And its divergence is at 3 places

    Example: A text that the viewer does not make
      Given the act 2018/1862 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      But the viewer does not make the text of 1 August 2022
      Then 2021/1133 makes no divergence

    Example: An act that a version includes
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the date of application of 2019/413 is a placeholder
      And 2019/413 makes no divergence

  @principle:the-language-of-the-reader
  Rule: the-acts-that-made-a-text-in-the-language · The acts that made a text, in the language
    # @start region="the-acts-that-made-a-text-in-the-language"
    The acts that made the text of a version in a language are the acts and corrigenda with these
    two properties:
    - The Publications Office lists them for the version.
    - They change the text of the version in that language.

    An act changes the text in a language unless each of its amendments is for other languages
    only. A corrigendum counts only if the Publications Office publishes it in that language.
    # @end

    Example: An act that changes only the German text
      Given the act 2015/1998 as Cellar has it
      Then in English, no act made the text of 12 April 2022
      And in German, these acts made the text of 12 April 2022: 2022/463

    Example: Corrigenda published in some languages only
      Given the act 2015/1998 as Cellar has it
      Then in English, these acts made the text of 29 February 2016: 2015/2426
      And in Swedish, these acts made the text of 29 February 2016: Corrigendum 2 to 2015/1998, 2015/2426
      And in German, these acts made the text of 29 February 2016: Corrigendum 2 to 2015/1998, Corrigendum 4 to 2015/1998, 2015/2426

  @principle:where-the-text-is-not-the-law
  Rule: where-the-text-of-a-day-is-not-the-law · The acts for which the text of a day is not the law
    # @start region="where-the-text-of-a-day-is-not-the-law"
    The text of a day is not the law for these acts:
    - the act itself, while it is in force and does not apply in full (its deferred application)
    - a prospective amendment of the day: the text has its changes before they apply
    - a pending amendment of the day, dated or undated: the text does not show its changes

    No other rule tells this.
    # @end

    Example: The act itself, an undated pending amendment and a prospective amendment
      Given the act 2018/1862 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then on 1 August 2022, the text is not the law for 2018/1862, 2021/1133, 2022/1190

    Example: A pending amendment
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then on 3 June 2017, the text is not the law for 2017/815
      And on 7 June 2017, the text is the law

    Example: The act itself only
      Given the act 2016/679 as Cellar has it
      Then on 1 January 2017, the text is not the law for 2016/679

  # The decisions of the viewer

  @principle:the-language-of-the-reader
  Rule: the-acts-that-can-make-a-divergence · The acts that can make the text and the law different
    # @start region="the-acts-that-can-make-a-divergence"
    An amending act can make the text and the law different in a language in these conditions:
    - A version includes it, or Cellar lists an amendment of the act by it.
    - Cellar lists no amendment by it, or one of its amendments is for that language.

    The act itself cannot make the text and the law different, also if Cellar lists an amendment
    of the act by the act.
    # @end

    Example: An act that a version includes, with no amendment in Cellar
      Given the act 185/2010 as Cellar has it
      Then Cellar lists no changed place for 1087/2011
      And 1087/2011 is a pending amendment from 17 November 2011, until the version of 1 February 2012 includes it

    Example: An act that Cellar lists an amendment by, and that no version includes
      Given the act 2018/1862 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then 2021/1133 is an undated pending amendment from 2 August 2021

    # 2017/837 corrects the Swedish and the Polish versions.
    Example: An act with amendments for other languages only
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then each amendment of 2017/837 is for other languages only
      And 2017/837 makes no divergence

    Example: An act that Cellar lists as an amending act of itself
      Given the act Decision 2020/348 as Cellar has it
      Then Cellar gives no day for the change of Decision 2020/348 at article 1
      But Decision 2020/348 cannot make the text and the law different in English

  Rule: places-with-the-same-answer-are-one-divergence · Places with the same answer are one divergence
    # @start region="places-with-the-same-answer-are-one-divergence"
    The places of an amending act with the same type of divergence, from the same day until the same
    day, are one divergence. Its places are in the order of the text of the first version that
    includes the act.
    # @end

    Example: The places of an act with the same answer are one divergence
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then 2017/2226 makes one divergence of 14 places

    Example: The places of an act in the order of the text
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then 2017/2226 is a prospective amendment from the version of 29 December 2017, until it applies on 12 October 2025
      And its divergence is at 14 places
      And the first two places of its divergence are article 10 paragraph 1 point (da) and article 10 paragraph 1 point (l)

  Rule: the-deferred-application-of-a-day · The deferred application of the act on a day
    # @start region="the-deferred-application-of-a-day"
    On a day of the deferred application of the act, the act has a deferred application. It is in
    part if the act applies in part on that day.
    # @end

    Example: An act that does not apply in part before it applies in full
      Given the act 2016/679 as Cellar has it
      Then on 1 January 2017, 2016/679 is in force and does not apply yet

    Example: A deferred application that is not in part
      Given the act 2016/679 as Cellar has it
      Then on 1 January 2017, the act has a deferred application: it applies in full from 25 May 2018

    Example: An act that applies in part before it applies in full
      Given the act 2018/1862 as Cellar has it
      Then on 1 August 2022, 2018/1862 applies in part
      And on 1 August 2022, the act has a deferred application in part: it applies in full from 7 March 2023
      And on 7 March 2023, the act has no deferred application
