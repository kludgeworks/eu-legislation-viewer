# SPDX-License-Identifier: MIT
Feature: The changes of one act
  The text after an amending act shows the changes of that act between its two texts. A comparison
  of two texts can also show only the changes of one act.

  # The decisions of the viewer

  # The owner decided this rule on 7 December 2026.
  # Known fault, to fix in a different unit: 2026/449 replaced annex points 12.9.3.14 and 12.9.3.15
  # of 2015/1998 (Annex, point 34). The text of 22 March 2026 puts the two points in a new level, and
  # the comparison pairs by number. So between the texts of 1 January 2026 and of 1 October 2026 it
  # shows each point as a deletion that names no act and an insertion. The page must show one change
  # of 2026/449 at each point.
  @revision-2
  Rule: this-act-or-a-different-act · The changes that count for one act
    A difference is a change of the act that made it. It keeps the name of that act. A difference
    that a different act made is not a change of the act. A difference for which the data names no
    act is not a change of the act. The number of changes of the act is the number of differences
    that are its changes.

    Example: A different act made a change
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      Then a difference made by 2019/413 counts for 2019/413 and not for 2021/255

    Example: The data names no act for a difference
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      And the difference at the changed article 98 paragraph 1 point (i)
      When the reader asks which acts made the change
      Then the sidenote names no act
      And the difference is not a change of Directive 2024/1619

    Example: The number of changes of 2026/449 between its two texts
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 1 October 2026
      Then 71 differences count for 2026/449

  Rule: chapter-the-annex-keeps-flat · The changes of an act in a chapter that the annex keeps flat
    Cellar can give a chapter of an annex as the place of a change, while the text keeps the chapter
    flat. Its points and its attachments are then next to it, not in it, and the chapter has no
    difference of its own. The changes of the act there are the differences that the act made in the
    points and the attachments that the chapter holds.

    Example: An act changed an attachment of a chapter
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      When the reader asks for the changes of 2019/413 at chapter 5
      Then its changes are 2 differences in Attachment 5-A

    @known-bug @ISS-272
    Example: An act changed an attachment of a chapter that Cellar names with its text
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      When the reader asks for the changes of 2019/413 at chapter 3
      Then its changes are 1 difference in Attachment 3-B

  Rule: differences-at-a-place · The differences at the place of a change
    The differences at a place are the differences of its occurrences and of the occurrences in
    them. If there are none, it is the one difference of the nearest occurrence that holds one of
    the occurrences.

    Example: A chapter that an act inserted whole
      Given the comparison of the texts of 2018/1862 of 3 August 2021 and of 1 August 2022
      When the reader asks for the differences at chapter IXa
      Then they are the difference at chapter IXa

    Example: The differences in a provision
      Given the comparison of the texts of 767/2008 of 29 December 2017 and of 12 October 2025
      When the reader asks for the differences at article 6
      Then they are 2 differences in article 6

    Example: A provision with no difference of its own, in a provision that an act inserted whole
      Given the comparison of the texts of 767/2008 of 29 December 2017 and of 12 October 2025
      When the reader asks for the differences at article 45c paragraph 3
      Then they are the difference at article 45c

    Example: A provision in a chapter that an act inserted whole
      Given the comparison of the texts of 767/2008 of 29 December 2017 and of 12 October 2025
      When the reader asks for the differences at article 22b paragraph 18
      Then they are the difference at chapter IIIa
