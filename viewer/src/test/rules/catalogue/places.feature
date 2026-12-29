# SPDX-License-Identifier: MIT
Feature: Places
  Which occurrences of a text the place of an amendment is, and how a page names the place. Cellar
  gives the place where an amendment acts, in its own codes: for example, the code for point 6.8.1.8
  of the annex. The viewer finds the place in the occurrences of a text, by their eIds. The changes
  are those to the English text. The texts are those that the converter has a sample of.

  A live provision is a provision that is not a kept deletion and is not in a kept deletion.

  @principle:where-a-change-shows
  Rule: a-place-is-the-occurrences-it-names · A place is the occurrences of the text that it names
    # @start region="a-place-is-the-occurrences-it-names"
    A place is the occurrence of the text that it names. A part of an occurrence that the text does
    not number, such as a subparagraph or a sentence, is in the occurrence that holds it. A range of
    points is each occurrence from the first point to the last.

    A text can keep a deleted provision and have a live provision with the same number. The place
    of the deletion or the repeal by the act that deleted the kept provision is the kept provision.
    The place of each other change at that number is the live provision, also a change of that act.

    A place that finds no occurrence, or that finds more than one occurrence where it names one,
    finds none.
    # @end

    Example: A point that the text has
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 2 July 2020, the change of 2026/449 at annex point 6.8.1.8 is point 6.8.1.8

    Example: A subparagraph and a sentence that the text does not number
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 29 February 2016, the change of 2026/449 at annex point 12.6.2 unnumbered paragraph 2 Text is in point 12.6.2

    Example: A range of points
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 29 February 2016, the change of 2025/920 at annex chapter 12 point 12.4.2.3-12.4.2.5 is each occurrence from point 12.4.2.3 to point 12.4.2.5

    Example: A number with a deleted point that the text keeps and a live point
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 22 March 2026, the repeal of 2019/103 at annex point 6.1.3 is the deleted annex point 6.1.3
      And in the text of 22 March 2026, the change of 2022/1174 at annex point 6.1.3 is annex point 6.1.3

    Example: A live article without a tag of its own, which the act that deleted the kept article inserted
      Given the act 752/1993 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 1 July 2004 keeps article 10, deleted by 1526/1998
      And the live article 10 in the text of 1 July 2004 has no tags of its own
      And in the text of 1 July 2004, the insertion of 1526/1998 at article 10 is article 10
      And in the text of 1 July 2004, the acts that changed article 10 are, newest first, 1526/1998
      And its only change by 1526/1998 is the insertion at article 10, from 1 September 1998

    Example: A deleted article that the text keeps, and the deletion by its act
      Given the act 752/1993 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 1 July 2004, the deletion of 1526/1998 at article 10 is the deleted article 10
      And in the text of 1 July 2004, the acts that changed the deleted article 10 are, newest first, 1526/1998
      And its only change by 1526/1998 is the deletion at article 10, from 1 September 1998

    Example: A paragraph in a kept deletion
      Given the act 2018/2019 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 23 June 2025 keeps article 2, deleted by 2019/2072
      And the text of 23 June 2025 has "art_2/unp_1" only in a kept deletion

    Example: A point that the text does not have at this time
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 29 February 2016, the change of 2026/449 at annex point 6.8.1.8 is no occurrence

    Example: An indent that the text has two times
      Appendix 8-B has an indent 1 in two lists, so the place names none of the two.

      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 31 December 2021, the change of 2022/1174 at annex appendix 8-B unnumbered paragraph 2 indent 1 point (b) is no occurrence

  @principle:where-a-change-shows
  Rule: a-place-the-text-does-not-have · A place that the text does not have
    # @start region="a-place-the-text-does-not-have"
    A place that the text does not have is in the occurrence that holds it. For example, a point
    4.1.3.4 is in point 4.1.3.

    An act can insert an occurrence after the occurrence of the same number, with a letter after
    the number. Such an occurrence is at the occurrence of the number alone. For example, an
    Article 18a is at Article 18.

    If the text has no such occurrence, the place is in no occurrence.
    # @end

    Example: A point that an act inserts, in the text from before the act
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then on 3 June 2017, the reader gets the version of 29 February 2016
      And in the text of 29 February 2016, point 4.1.3 holds the change of 2017/815 at annex point 4.1.3.4

    Example: An article that an act inserts after the article of the number alone
      Given the act 2018/1862 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 3 August 2021, article 18 holds the change of 2021/1133 at article 18a

    Example: A chapter that an act inserts, which no occurrence of the text holds
      Given the act 2018/1862 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 3 August 2021, no occurrence holds the change of 2022/1190 at chapter IXa

  Rule: a-page-names-a-place-as-eur-lex-does · A page names a place as EUR-Lex does
    # @start region="a-page-names-a-place-as-eur-lex-does"
    A page names a place as EUR-Lex names the subdivision that an act modifies:
    - Each code of Cellar's place becomes its words in Cellar's table of subdivisions, from the
      outermost subdivision in.
    - Each other word stays as Cellar writes it.

    The annotations of amending acts from 2013 to 2018 write an appendix as the word APP, not as a
    code. So EUR-Lex shows APP.
    # @end

    Example: A point of a point of the one annex
      Given the act 2015/1998 as Cellar has it
      Then a page names the change of 2019/103 at Cellar's place "AN PO 1.3.1.1 PTA (g)" as "annex point 1.3.1.1 point (g)"

    Example: An appendix of a chapter of the annex
      Given the act 2015/1998 as Cellar has it
      Then a page names the change of 2019/103 at Cellar's place "AN CHA 5 APP 5-A" as "annex chapter 5 appendix 5-A"

    Example: The text of a chapter
      Given the act 2015/1998 as Cellar has it
      Then a page names the change of 2019/413 at Cellar's place "AN CHA 4 TXT" as "annex chapter 4 Text"

    Example: An appendix that an older annotation does not code
      Given the act 2015/1998 as Cellar has it
      Then a page names the change of 2015/2426 at Cellar's place "AN CHA 5 APP 5-A" as "annex chapter 5 APP 5-A"

    Example: A subparagraph, which Cellar calls an unnumbered paragraph
      Given the act Directive 2013/36 as Cellar has it
      Then a page names the change of Directive 2019/2034 at Cellar's place "AR 114 PA 1 ALN 1" as "article 114 paragraph 1 unnumbered paragraph 1"

    Example: A point of a point of a subparagraph
      Given the act 767/2008 as Cellar has it
      Then a page names the change of 2021/1134 at Cellar's place "AR 18 PA 6 ALN 1 PTA (a) PTI (ii)" as "article 18 paragraph 6 unnumbered paragraph 1 point (a) point (ii)"
