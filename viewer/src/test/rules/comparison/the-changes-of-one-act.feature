# SPDX-License-Identifier: MIT
Feature: The changes of one act
  The reader can limit a comparison to the changes of one act. The page of an amending act shows
  them.

  @principle:where-a-change-shows
  Rule: chapter-the-annex-keeps-flat · The changes of an act in a chapter that the annex keeps flat
    # @start region="chapter-the-annex-keeps-flat"
    Cellar can give a chapter of an annex as the place of a change, while the text keeps the chapter
    flat. Its points and its attachments are then next to it, not in it, and the chapter has no
    difference of its own. The changes of the act there are the differences that the act made in the
    points and the attachments that the chapter holds.
    # @end

    Example: An act changed an attachment of a chapter
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      When the reader asks for the changes of 2019/413 at annex chapter 5
      Then its changes are 2 differences in Attachment 5-A

  @principle:where-a-change-shows
  Rule: differences-at-a-place · The differences at the place of a change
    # @start region="differences-at-a-place"
    The differences at a place are the differences of its occurrences and of the occurrences in
    them. If there are none, it is the one difference of the nearest occurrence that holds one of
    the occurrences.
    # @end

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

    Example: A place of two provisions
      Given the comparison of the texts of 2018/1862 of 3 August 2021 and of 1 August 2022
      When the reader asks for the differences at the place of these provisions
        | article 3 point 8      |
        | article 20 paragraph 2 |
      Then they are the differences at these provisions
        | article 3 point 8                |
        | article 20 paragraph 2 point (b) |

  Rule: the-later-text-of-an-amending-act · The later text of an amending act
    # @start region="the-later-text-of-an-amending-act"
    The later text of an amending act is the last text with a difference that the amending act made
    since the text before.
    If no such text follows the first text, the first text is the later text.
    # @end

    Example: An act with changes from two days
      Given the comparison history of 2015/1998
      And the comparison uses the sample texts
      Then the changes of 2026/449 show between the texts of 1 January 2026 and of 1 October 2026

    Example: One text includes the act
      Given the comparison history of 2018/1862
      Then the changes of 2022/1190 show between the texts of 3 August 2021 and of 1 August 2022

    Example: A later text has more changes of the same act
      Given the comparison history of Directive 2013/36
      And the comparison uses the sample texts
      Then the changes of Directive 2024/1619 show between the texts of 9 January 2024 and of 11 January 2026

    Example: Points move into a first paragraph with the same words
      Given the comparison history of 767/2008
      And the comparison uses the sample texts
      Then the changes of 2019/817 show between the texts of 29 December 2017 and of 11 June 2019

    Example: Other acts make changes after the last change
      Given the comparison history of 767/2008
      And the comparison uses the sample texts
      Then the changes of 2021/1134 show between the texts of 11 June 2019 and of 3 August 2023

    Example: The earlier text is the act as adopted
      Given the comparison history of 2023/2713
      And the comparison uses the sample texts
      Then the changes of 2025/2526 show between the act as adopted and the text of 1 May 2026

    Example: Texts with changes of other acts come between the first text and the later text
      Given the comparison history of 2015/1998
      And the comparison uses the sample texts
      Then the changes of 2019/103 show between the texts of 6 February 2018 and of 31 December 2021

    Example: Two texts after the first text have changes of the act
      Given the comparison history of 2015/1998
      And the comparison uses the sample texts
      Then the changes of 2021/255 show between the texts of 2 July 2020 and of 1 January 2026

  # The decisions of the viewer

  # The owner decided this rule on 7 December 2026.
  @principle:no-guess
  Rule: this-act-or-a-different-act · The changes that count for one act
    # @start region="this-act-or-a-different-act"
    A difference is a change of the act that made it. It keeps the name of that act. A difference
    that a different act made is not a change of the act. A difference for which the data names no
    act is not a change of the act. The number of changes of the act is the number of differences
    that are its changes.
    In a comparison of the texts after two amending acts, each difference counts.
    # @end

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

    Example: A comparison of the texts after two amending acts
      Given the comparison history of Directive 2013/36
      And the comparison uses the sample texts
      And the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      Then the changes of Directive 2022/2556 show between the texts of 30 December 2024 and of 17 January 2025
      And the changes of Directive 2024/1619 show between the texts of 9 January 2024 and of 11 January 2026
      And 161 differences count for Directive 2024/1619
      But each of its 168 differences counts in the comparison of the text after Directive 2022/2556 with the text after Directive 2024/1619
      And the data names no act for 7 of them

  # A comparison of the changes of one act is of the two texts of its changes, not of the law on a
  # day.
  Rule: one-act-has-no-day-of-the-law · A comparison of the changes of one act has no day of the law
    # @start region="one-act-has-no-day-of-the-law"
    A comparison of only the changes of one act does not say that a change does not apply yet.
    # @end

    Example: A change of the act does not apply on the day of its later text
      Given the comparison of the texts of 2018/1862 of 3 August 2021 and of 1 August 2022
      Then the comparison says that the change of 2022/1190 at article 24 paragraph 1 does not apply yet
      But the comparison of only the changes of 2022/1190 does not say that a change does not apply yet
