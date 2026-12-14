# SPDX-License-Identifier: MIT
Feature: The changes of one act
  The reader can limit a comparison to the changes of one act. The page of an amending act shows
  them.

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

  @revision-2
  Rule: two-texts-of-an-amending-act · The two texts of an amending act
    The later text is the last text with a difference that the act made since the text before.
    If no such text follows the first text that includes the act, the first text is its later text.

    The earlier text is the text before the first text that includes the act.
    An amending act that no text includes has no texts.
    The act as adopted has its original text and no earlier text.

    Example: An act with changes from two days
      Given the comparison history of 2015/1998
      And the comparison uses the sample texts
      Then the changes of 2026/449 show between the texts of 1 January 2026 and of 1 October 2026

    Example: One text includes the act
      Given the comparison history of 2018/1862
      Then the changes of 2022/1190 show between the texts of 3 August 2021 and of 1 August 2022

    Example: One text first includes two acts
      Given the comparison history of 2015/1998
      Then the changes of 2019/413 show between the texts of 2 July 2020 and of 15 March 2021
      And the first text of 2021/255 is the text of 15 March 2021

    Example: A later text has more changes of the same act
      Given the comparison history of Directive 2013/36
      And the comparison uses the sample texts
      Then the first text of Directive 2024/1619 is the text of 29 July 2024
      And the changes of Directive 2024/1619 show between the texts of 9 January 2024 and of 11 January 2026

    Example: No text includes the act
      Given the comparison history of 2018/1862
      Then no texts show the changes of 2021/1133

    Example: The earlier text of the first amending act
      Given the comparison history of 2015/1998
      Then the changes of 2015/2426 show between the texts of 15 November 2015 and of 29 February 2016

    Example: The act as adopted
      Given the comparison history of 2015/1998
      Then the act as adopted has only the text of 15 November 2015

    Example: Points move into a first paragraph with the same words
      Given the comparison history of 767/2008
      And the comparison uses the sample texts
      Then the changes of 2019/817 show between the texts of 29 December 2017 and of 11 June 2019

    Example: Other acts make changes after the last change
      Given the comparison history of 767/2008
      And the comparison uses the sample texts
      Then the first text of 2021/1134 is the text of 3 August 2021
      And the changes of 2021/1134 show between the texts of 11 June 2019 and of 3 August 2023

    Example: The earlier text is the act as adopted
      Given the comparison history of 2023/2713
      And the comparison uses the sample texts
      Then the first text of 2025/2526 is the text of 20 December 2025
      And the changes of 2025/2526 show between the act as adopted and the text of 1 May 2026
