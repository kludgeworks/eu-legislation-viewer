# SPDX-License-Identifier: MIT
Feature: The history of an act
  The history of an act:
  - which acts are in it, and in which order
  - its corrigenda
  - the days on which an act changes it
  - the changes of each amending act

  A change shows one time, at the provision where the act made it. A change is in the history of
  each provision that has words from it. When an act replaces or inserts a provision, each provision
  in it has words from that act.

  These rules read the versions and the amendments that Cellar gives, and the tags of the texts that
  the viewer makes.

  The first text of an amending act is the first text that includes it.

  @principle:a-corrigendum-corrects
  @principle:the-language-of-the-reader
  Rule: the-amending-acts-of-an-act · The amending acts of an act
    # @start region="the-amending-acts-of-an-act"
    They are the acts that its versions in the language integrate, and the acts that Cellar
    annotates amendments of. If no version is in the language, all its versions count. An act can
    be in no version at this time. The act itself and the corrigenda do not count: a corrigendum is
    not an amending act. An act that corrects only other languages does not count.
    # @end

    Example: The amending acts of an act in English
      Given the act 2015/1998 as Cellar has it
      Then the amending acts of the act in English are, oldest first:
        | 2015/2426 |
        | 2017/815  |
        | 2018/55   |
        | 2019/103  |
        | 2019/413  |
        | 2019/1583 |
        | 2020/111  |
        | 2020/910  |
        | 2021/255  |
        | 2022/421  |
        | 2022/1174 |
        | 2023/566  |
        | 2024/1255 |
        | 2024/2108 |
        | 2025/920  |
        | 2026/449  |

    Example: An act that corrects only other languages
      Given the act 2015/1998 as Cellar has it
      Then 2017/837 is not an amending act of the act in English
      But 2017/837 is an amending act of the act in Swedish
      And 2017/837 is an amending act of the act in Polish

    Example: An act that no version includes at this time
      Given the act 2018/1862 as Cellar has it
      Then no version of the act includes 2021/1133
      But 2021/1133 is an amending act of the act in English

    Example: An act with no version in the language
      Given the act 692/2008 as Cellar has it
      Then no version of the act is in Irish
      And Cellar annotates no amendment of 519/2013
      But 519/2013 is an amending act of the act in Irish

  Rule: the-order-of-the-amending-acts · The order of the amending acts
    # @start region="the-order-of-the-amending-acts"
    The amending acts are in the order of their publication in the Official Journal. The oldest is
    first. Two acts of one day are in the order of their CELEX numbers. The day from which an act
    applies does not change its position. Cellar gives no day of publication for an act of
    accession. These acts are after the other amending acts, the oldest first.
    # @end

    Example: An act that applies later than an act with a later day of publication
      Given the act 2015/1998 as Cellar has it
      Then the Official Journal published 2019/1583 on 26 September 2019
      And the Official Journal published 2020/111 on 27 January 2020
      And 2019/1583 is before 2020/111 in the amending acts of the act in English
      And 2019/1583 is before 2021/255 in the amending acts of the act in English

    Example: Two acts that the Official Journal published on one day
      Given the act 2018/2019 as Cellar has it
      Then the Official Journal published 2025/1088 on 3 June 2025
      And the Official Journal published 2025/1091 on 3 June 2025
      And 2025/1088 is before 2025/1091 in the amending acts of the act in English

    Example: Acts of accession, after the other amending acts
      Given the act 6/2002 as Cellar has it
      Then Cellar gives no day of publication for these acts, by their CELEX numbers:
        | 12003T/ACT |
        | 12005S     |
        | 12012J/ACT |
      And the Official Journal published 1891/2006 on 29 December 2006
      And the Official Journal published 2024/2822 on 18 November 2024
      And the last amending acts of the act in English are, by their CELEX numbers:
        | 12003T/ACT |
        | 12005S     |
        | 12012J/ACT |

  @principle:where-a-change-shows
  @principle:the-language-of-the-reader
  Rule: the-changes-of-an-amending-act · The changes of an amending act, in the order of the text
    # @start region="the-changes-of-an-amending-act"
    The changes of an amending act are its amendments that change the words in the language. They
    are in the order of the latest text that the viewer makes: a change has the position of its
    place in that text. A place that the text does not have has the position of the occurrence that
    holds it. While the viewer makes no text, the changes are in the order of the data.
    # @end

    Example: The changes in the order of the text
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the latest text that the viewer makes is the text of 1 October 2026
      And 2017/815 has 62 changes, and the first three, in the order of the text, are at:
        | annex point 1.0.3              |
        | annex point 1.1.3.1            |
        | annex point 1.2.6.2 paragraph 2 |

    Example: Places that the latest text does not have are where the occurrence that holds them is
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the order of the text, these changes of 2017/815 come one after the other:
        | annex point 6.4.1.6 paragraph 2 |
        | annex point 6.5.4                |
        | annex point 6.5.6                |
        | annex point 6.5.5                |
        | annex point 6.5.1                |
      And the text of 1 October 2026 does not have point 6.5.4, point 6.5.5 or point 6.5.6
      And point 6.5.4, point 6.5.5 and point 6.5.6 are in point 6.5 of the text of 1 October 2026

    Example: The changes in the language
      Given the act 2015/1998 as Cellar has it
      Then 2017/837 has no changes in English
      But 2017/837 has changes in Polish

    Example: While the viewer makes no text
      Given the act 2015/1998 as Cellar has it
      Then 2017/815 has 62 changes, and the first three, in the order of the data, are at:
        | annex point 6.8.3.6 |
        | annex point 6.8.3.7 |
        | annex point 6.5.1   |

  @principle:a-corrigendum-corrects
  @principle:the-language-of-the-reader
  Rule: the-corrigenda-of-an-act · The corrigenda of an act
    # @start region="the-corrigenda-of-an-act"
    A corrigendum belongs to the act that it corrects: the act itself, or an amending act. A
    corrigendum is in only the languages that it corrects. So a corrigendum does not count if its
    publication has no title in the language. A corrigendum counts only if the versions in the
    language integrate it, or if Cellar annotates amendments of it. If no version is in the
    language, all its versions count.
    # @end

    Example: A corrigendum of the act itself
      Given the act 767/2008 as Cellar has it
      Then the corrigenda of 767/2008 in English are Corrigendum 5 to 767/2008
      And the corrigenda of 767/2008 in German are none

    Example: A corrigendum of an amending act
      Given the act 767/2008 as Cellar has it
      Then the corrigenda of 2024/1356 in English are Corrigendum 1 to 2024/1356

    Example: A corrigendum that corrects only a different language
      Given the act 2015/1998 as Cellar has it
      Then the corrigenda of 2017/815 in English are none
      But the corrigenda of 2017/815 in German are Corrigendum 1 to 2017/815

    # Only Corrigendum 1 has an Irish title. The consolidation of 13 January 2010 integrates it.
    Example: A corrigendum of an act with no version in the language
      Given the act 20/2010 as Cellar has it
      Then no version of the act is in Irish
      And the corrigenda of 20/2010 in Irish are Corrigendum 1 to 20/2010

  Rule: the-first-text-of-an-amending-act · The first text of an amending act, and the text before it
    # @start region="the-first-text-of-an-amending-act"
    The earlier text of an amending act is the text before its first text.
    The earlier text can be the act as adopted.
    If no text includes the amending act, it has no first text and no earlier text.
    # @end

    Example: One text first includes two acts
      Given the act 2015/1998 as Cellar has it
      Then the first text of 2019/413 is the text of 15 March 2021
      And the earlier text of 2019/413 is the text of 2 July 2020
      And the first text of 2021/255 is the text of 15 March 2021

    Example: The earlier text of the first amending act
      Given the act 2015/1998 as Cellar has it
      Then the first text of 2015/2426 is the text of 29 February 2016
      And the earlier text of 2015/2426 is the text of 15 November 2015

    Example: Other acts make changes after the first text
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the first text of 2021/1134 is the text of 3 August 2021
      And the earlier text of 2021/1134 is the text of 11 June 2019

    Example: A later text has more changes of the same act
      Given the act Directive 2013/36 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the first text of Directive 2024/1619 is the text of 29 July 2024
      And the earlier text of Directive 2024/1619 is the text of 9 January 2024

    Example: The earlier text is the act as adopted
      Given the act 2023/2713 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the first text of 2025/2526 is the text of 20 December 2025
      And the earlier text of 2025/2526 is the act as adopted

    Example: No text includes the act
      Given the act 2018/1862 as Cellar has it
      Then 2021/1133 has no first text

    # The English versions start with the text of 1 July 2004. Each of them includes 656/2004.
    Example: The first text of the act includes the act
      Given the act 752/1993 as Cellar has it
      Then the first text of 656/2004 is the text of 1 July 2004
      And 656/2004 has no earlier text

  # Find gives the text after this act.
  Rule: the-last-amending-act-in-a-text · The last amending act that a text includes
    # @start region="the-last-amending-act-in-a-text"
    It is the last amending act, in the order of the amending acts, that a version includes. If no
    version includes an amending act, the act as adopted takes its place.
    # @end

    Example: The last amending act is in a text
      Given the act 2015/1998 as Cellar has it
      Then the last amending act in a text is 2026/449

    # Cellar annotates amendments of Decision 2026/2716, but no version includes it.
    Example: No text includes the last amending act
      Given the act Decision 2023/740 as Cellar has it
      Then Decision 2026/2716 is an amending act of the act in English
      And the last amending act in a text is Decision 2026/2032

    # The one consolidation includes only a corrigendum.
    Example: No text includes an amending act
      Given the act 331/2005 as Cellar has it
      Then 944/2005 is an amending act of the act in English
      And the last amending act in a text is the act as adopted

  @principle:one-version-unchanged
  @principle:no-guess
  Rule: the-text-of-the-act-as-adopted · The text of the act as adopted
    # @start region="the-text-of-the-act-as-adopted"
    The text of the act as adopted is its original text. It has no earlier text. If the act has no
    original text, it has no text as adopted.
    # @end

    Example: An act with an original text
      Given the act 2015/1998 as Cellar has it
      Then the text of the act as adopted is the text of 15 November 2015

    Example: An act with no original text
      Given the act 1073/2013 as Cellar has it
      Then the act has no original text
      And the act has no text as adopted

  Rule: the-occurrences-of-a-change · The occurrences of a change
    # @start region="the-occurrences-of-a-change"
    The occurrences of a change are the occurrences of its place in the first text of its amending
    act. If that text does not have the place, they are the occurrences of the place in the text
    before it. A part that the text does not number, such as a sentence, is in the occurrence that
    holds it. If the two texts do not have the place, the change has no occurrences, also if an
    occurrence of the text holds the place.
    # @end

    Example: The first text of the act has the place
      Given the act 2018/1862 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the occurrences of the change of 2022/1190 at article 79 paragraph 7 are article 79 paragraph 7 of the first text of 2022/1190

    Example: The two texts do not have the place itself
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the first text of 810/2009 is the text of 5 April 2010
      And the occurrences of the change of 810/2009 at article 9.4 are article 9 point 4 of the first text of 810/2009

    # The text of 3 August 2021 has two annexes. The text of 11 June 2019 has one.
    Example: The first text of the act does not have the place, and the text before it has it
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the first text of 2021/1152 is the text of 3 August 2021
      And the occurrences of the change of 2021/1152 at annex are annex of the text before the first text of 2021/1152

    Example: An article that an act inserts, which the two texts do not have
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the first text of 2021/1134 is the text of 3 August 2021
      And the change of 2021/1134 at article 9a has no occurrences

  @principle:no-guess
  Rule: the-other-acts-of-its-version · A change that one of two acts made
    # @start region="the-other-acts-of-its-version"
    The text tags most changes with the act that made them. If the first version with an act
    integrates other acts also, a change with no tag can be of each of them. The other acts are
    the acts of that version, without the corrigenda and without the act itself.
    # @end

    Example: Two acts of one version
      Given the act 2015/1998 as Cellar has it
      Then the other acts of the first version with 2021/255 are 2019/413
      And the other acts of the first version with 2019/413 are 2021/255

    Example: A version with corrigenda
      Given the act 767/2008 as Cellar has it
      Then the first version with 2017/2226 is the version of 11 June 2019
      And the other acts of the first version with 2017/2226 are 2019/817

    Example: An act alone in its version
      Given the act 2018/1862 as Cellar has it
      Then the other acts of the first version with 2022/1190 are none

  # Reason: an act that replaced or inserted an occurrence whole gave the wording of all that is in
  # that occurrence.
  @principle:where-a-change-shows
  @principle:tags-and-cellar
  Rule: the-history-of-a-provision · The acts that changed one provision
    # @start region="the-history-of-a-provision"
    A change at the occurrence of the provision is a change of the provision. So is a change at a
    part of it that the text does not number, and a change at an occurrence that holds the
    provision. A change at an occurrence in the provision is not in its history: that occurrence
    has its own history. An act that the text tags the occurrence with changed the provision, also
    if Cellar annotates no change of it there.

    The history names only acts that the text includes. The history names each act one time.
    The newest act is first.
    # @end

    Example: The changes of a provision and of the occurrence that holds it
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 12 October 2025, the acts that changed article 6 paragraph 2 are, newest first, 2021/1152, 2021/1134, 2019/817
      And 2021/1134 changed it at article 6
      And 2021/1152 changed it at article 6 paragraph 2
      And the text of 12 October 2025 tags article 6 paragraph 2 with 2021/1152

    Example: A point in a point that an act replaced whole
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 22 March 2026, the acts that changed annex point 1.2.3.1 are, newest first, 2019/103
      And 2019/103 changed it at annex point 1.2.3

    Example: A change in the provision is not in its history
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 12 October 2025, 2021/1152 did not change article 6

    Example: A change at a part that the text does not number
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 12 October 2025, the acts that changed article 9 are, newest first, 810/2009
      And 810/2009 changed it at article 9.4

    Example: An act that the text tags the provision with
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 12 October 2025, the acts that changed article 10 paragraph 1 point (k) include 2017/2226
      And the text tags it with 2017/2226, which Cellar names no change of there

    Example: A tag names a newer act and Cellar names a change of a later act
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 29 December 2017, the acts that changed article 10 paragraph 1 point (k) are, newest first, 2017/2226, 810/2009
      And the text tags it with 2017/2226, which Cellar names no change of there
      And Cellar names a change of 2023/2667 at article 10 paragraph 1 point (k)

    Example: A later act deletes a provision that the text has
      Given the act 2018/1862 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar names a change of 2022/1190 at article 48 paragraph 9
      And in the text of 3 August 2021, 2022/1190 did not change article 48 paragraph 9
      And the text of 3 August 2021 has no link to the history of article 48 paragraph 9

    Example: A corrigendum that the text tags a provision with
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 29 December 2017 tags article 5 paragraph 1 with Corrigendum 5 to 767/2008
      And in the text of 29 December 2017, the acts that changed article 5 paragraph 1 include Corrigendum 5 to 767/2008

    Example: A provision without tags gets the tag of the chapter that an act inserted whole
      Given the act Directive 2013/36 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 11 January 2026 tags title III chapter 3 with Directive 2024/1619
      And in the text of 11 January 2026, the acts that changed article 27a include Directive 2024/1619
      And the text tags it with Directive 2024/1619, which Cellar names no change of there

    Example: Words that an act deleted in the provision, where Cellar also names the change
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 12 October 2025 tags article 19 paragraph 2 point (c) with 810/2009
      And in the text of 12 October 2025, the acts that changed article 19 paragraph 2 point (c) include 810/2009

    Example: A deleted provision in the provision is not in its history
      Given the act 2018/1862 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 1 August 2022 keeps article 48 paragraph 9, deleted by 2022/1190
      And in the text of 1 August 2022, 2022/1190 did not change article 48

  @principle:where-a-change-shows
  @principle:tags-and-cellar
  Rule: the-history-of-a-deleted-provision · The history of a deleted provision that the text keeps
    # @start region="the-history-of-a-deleted-provision"
    A deleted provision that the text keeps has a history of its own: each change that has the
    deleted provision as its place. If the text has no live provision with its number, each change
    at that number is in its history. Its history also has the act that its tag names, also if
    Cellar annotates no change of that act at it. Then the change of that act at the provision that
    holds it gives the day of the deletion. The history names only acts that the text includes.
    The newest act is first.
    # @end

    Example: A deleted provision and a live provision with the same number
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 22 March 2026 keeps annex point 6.1.3, deleted by 2019/103
      And Cellar names a change of 2019/103 at annex point 6.1.3
      And in the text of 22 March 2026, the acts that changed annex point 6.1.3 are, newest first, 2022/1174
      And in the text of 22 March 2026, 2019/103 did not change annex
      And in the text of 22 March 2026, the acts that changed the deleted annex point 6.1.3 are, newest first, 2019/103
      And 2019/103 changed it at annex point 6.1.3

    Example: A later act inserts a provision with the same number
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 31 December 2021 has only the deleted annex point 6.1.3
      And Cellar names a change of 2022/1174 at annex point 6.1.3
      And in the text of 31 December 2021, the acts that changed the deleted annex point 6.1.3 are, newest first, 2019/103

    Example: A deleted article that the text keeps, and no article with its number
      Given the act 2018/2019 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 23 June 2025 keeps article 2, deleted by 2019/2072
      And the text of 23 June 2025 has only the deleted article 2
      And in the text of 23 June 2025, the acts that changed the deleted article 2 are, newest first, 2019/2072
      And 2019/2072 changed it at article 2

    Example: A deleted point with no live point at its number, and changes of other acts at it
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 22 March 2026 keeps annex point 6.8.1.7, deleted by 2026/449
      And the text of 22 March 2026 has only the deleted annex point 6.8.1.7
      And in the text of 22 March 2026, the acts that changed the deleted annex point 6.8.1.7 are, newest first, 2026/449, 2021/255, 2020/910
      And 2020/910 changed it at annex point 6.8.1.7

    Example: A deleted provision with no change of its act at it
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 12 October 2025 keeps article 4 point 1 point (b), deleted by 810/2009
      And in the text of 12 October 2025, the acts that changed the deleted article 4 point 1 point (b) are, newest first, 810/2009
      And the text tags it with 810/2009, which deleted it
      And Cellar names no change of 810/2009 there
      And the deletion applies from 5 April 2010, the day of the change of 810/2009 at article 4.1

  @principle:tags-and-cellar
  Rule: the-history-of-the-title · The history of the title of an act
    # @start region="the-history-of-the-title"
    The title of the act has a history. It is each change that Cellar annotates at the title
    of the act, and each act that the text tags in the title. The history names only acts that
    the text includes.
    # @end

    Example: The title of the act
      Given the act Directive 2013/36 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 11 January 2026 tags the title of the act with Directive 2019/2034
      And in the text of 11 January 2026, the acts that changed the title of the act are, newest first, Directive 2019/2034
      And Directive 2019/2034 changed it at title

    Example: A later act changes the title
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar names a change of 2021/1134 at title
      And in the text of 29 December 2017, the title of the act has no history

  @principle:where-a-change-shows
  @principle:tags-and-cellar
  Rule: the-link-to-a-history · The link to the history of a provision
    # @start region="the-link-to-a-history"
    A provision has a link to its history if the history names an act, and if one of these applies:
    - Cellar names a change by an act that the history names, at the provision or in a part of it
      that the text does not number.
    - The history of the provision that holds it names different acts. This applies also if no
      provision of the text holds it.

    The history of a provision opens at its address if it names an act.
    # @end

    Example: A point with the same history as the point that holds it
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 22 March 2026, the acts that changed annex point 1.2.3 are, newest first, 2019/103
      And in the text of 22 March 2026, the acts that changed annex point 1.2.3.1 are, newest first, 2019/103
      And the text of 22 March 2026 has a link to the history of annex point 1.2.3
      And the text of 22 March 2026 has no link to the history of annex point 1.2.3.1
      And in the text of 22 March 2026, the history of annex point 1.2.3.1 opens at its address

    Example: A point that an act changed, in a point with the same acts in its history
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 22 March 2026, the acts that changed annex point 6.6.2 are, newest first, 2017/815
      And in the text of 22 March 2026, the acts that changed annex point 6.6.2.2 are, newest first, 2017/815
      And 2017/815 changed it at annex point 6.6.2.2
      And the text of 22 March 2026 has a link to the history of annex point 6.6.2.2

    Example: A point with fewer acts in its history than the point that holds it
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 22 March 2026, the acts that changed annex point 3.1.3 are, newest first, 2022/1174, 2019/103
      And in the text of 22 March 2026, the acts that changed annex point 3.1.3 point (a) are, newest first, 2022/1174
      And its only change by 2022/1174 is the replacement at annex point 3.1.3, from 1 July 2022
      And the text of 22 March 2026 has a link to the history of annex point 3.1.3 point (a)

    Example: A deleted point that the text keeps
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 22 March 2026 keeps annex point 6.8.1.7, deleted by 2026/449
      And the text of 22 March 2026 has a link to the history of the deleted annex point 6.8.1.7

    Example: The title, which no provision holds
      Given the act Directive 2013/36 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 11 January 2026, the acts that changed the title of the act are, newest first, Directive 2019/2034
      And the text of 11 January 2026 has a link to the history of the title of the act

  @principle:a-corrigendum-corrects
  @principle:acts-between-the-texts
  Rule: the-amending-acts-between-two-days · The amending acts between two days
    # @start region="the-amending-acts-between-two-days"
    The amending acts between two days are the acts that some versions include. These versions
    start after the version of the earlier day. The last of them is the version of the later day.
    An earlier version can include an act. A later part of the act can then start to apply on the
    first day of one of these versions. Then the act is also between the two days.

    The acts are in the order of the versions. A corrigendum is not an amending act. If a day is
    before the first version of the act, there are none: the act has no text on that day. For one
    provision, they are those of them that are in the history of the provision. A comparison of two
    whole texts covers the same acts.
    # @end

    Example: Two acts between two days
      Given the act 2015/1998 as Cellar has it
      Then the amending acts between 2 July 2020 and 15 March 2021 are 2019/413, 2021/255

    Example: The acts of two versions, in the order of the versions
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the amending acts between 1 April 2020 and 15 March 2021 are 2020/910, 2019/413, 2021/255
      And a comparison of the texts of 1 April 2020 and of 15 March 2021 covers 2020/910, 2019/413, 2021/255

    Example: The acts of many versions, in the order of the versions
      Given the act 2015/1998 as Cellar has it
      Then the amending acts between 1 January 2019 and 1 June 2021 are 2019/103, 2020/111, 2020/910, 2019/413, 2021/255

    Example: An act that no version includes is not between two days
      Given the act 2018/1862 as Cellar has it
      Then the amending acts between 3 August 2021 and 1 August 2022 are 2022/1190

    Example: An act that the text tags before Cellar lists it, and a corrigendum
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar lists Corrigendum 5 to 767/2008 for the version of 29 December 2017
      And the version of 29 December 2017 includes Corrigendum 5 to 767/2008, 2017/2226
      And the amending acts between 18 October 2013 and 29 December 2017 are 2017/2226
      And a comparison of the texts of 18 October 2013 and of 29 December 2017 covers 2017/2226

    Example: An act that Cellar lists again when a later part of it applies
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the amending acts between 27 December 2023 and 12 October 2025 are 2017/2226

    Example: A later part of an act that an earlier version includes
      Given the act Directive 2013/36 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Directive 2024/1619 changes the act on 29 July 2024, 11 January 2026, 11 July 2026 and 11 January 2027
      And the amending acts between 17 January 2025 and 11 January 2026 are Directive 2024/1619
      And a comparison of the texts of 17 January 2025 and of 11 January 2026 covers Directive 2024/1619

    Example: A day before the first version
      Given the act 2015/1998 as Cellar has it
      Then the act has no amending acts between 1 January 2015 and 15 March 2021

    Example: The acts between two days that changed one provision
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then of the amending acts between 29 December 2017 and 12 June 2026, those that changed article 6 paragraph 2 in the text of 12 October 2025 are 2019/817, 2021/1134, 2021/1152

  @principle:days-from-cellar
  Rule: the-days-of-change · The days on which an amending act changes the act
    # @start region="the-days-of-change"
    The days on which an amending act changes the act:
    - An act that applies from one day changes the act on that day.
    - An act that applies from more than one day changes the act on each day from which a part of
      it applies. Its entry into force is such a day only if it is the first day from which a part
      applies.
    - An act in force changes the act on the day of its entry into force if Cellar does not tell
      from when it applies.
    - An act that applies from a day that Cellar does not know changes the act on no day.
    # @end

    Example: The days of change of an act
      Given the act 2015/1998 as Cellar has it
      Then the act changes on 22 days
      And on 31 December 2021, these acts change the act: 2019/103, 2019/1583
      And 2017/815 changes the act on 1 June 2017
      And 2019/413 changes the act on no day

    Example: An act that applies from more than one day, from its entry into force
      Given the act 2015/1998 as Cellar has it
      Then 2021/255 changes the act on 11 March 2021, 15 March 2021, 1 July 2021 and 1 March 2022

    Example: An act that applies from more than one day, after its entry into force
      Given the act Directive 2013/36 as Cellar has it
      Then the entry into force of Directive 2024/1619 is 9 July 2024
      And Directive 2024/1619 changes the act on 29 July 2024, 11 January 2026, 11 July 2026 and 11 January 2027

    Example: An act in force, where Cellar does not tell from when it applies
      Given the act Directive 2013/36 as Cellar has it
      Then Directive 2015/2366 changes the act on 12 January 2016

  # Reason: a replacement removes the old provision and writes the new provision.
  @principle:acts-between-the-texts
  @principle:the-language-of-the-reader
  Rule: cellars-amendments-that-count · Which of Cellar's amendments count
    # @start region="cellars-amendments-that-count"
    A sidenote reads only some of Cellar's amendments. An amendment counts if the two conditions are
    correct:
    - An act between the two texts made the amendment.
    - The amendment changes the text in the language of the page.

    An amendment that applies only after the later text does not count. It is a later part of the
    act, and the later text does not have that part.

    The viewer finds each amendment on one of the two texts:
    - a deletion or a repeal: on the earlier text, else on the later text, which keeps the deleted
      occurrence
    - an addition or a replacement: on the later text

    The two texts can have a replaced provision at different places. Then the viewer finds the
    replacement on the two texts.
    # @end

    Background:
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample

    Example: The amendments of the acts between the two texts
      Given the two texts of 2 July 2020 and of 15 March 2021
      Then Cellar's amendments that count are those of 2019/413, 2021/255

    Example: An act that changes only other languages
      Given the two texts of 29 February 2016 and of 7 June 2017
      Then Cellar's amendments that count are those of 2017/815
      And 2017/837 is between the two texts
      But none of the amendments of 2017/837 count

    Example: An amendment that applies only after the later text
      Given the two texts of 2 July 2020 and of 15 March 2021
      Then Cellar's amendment of 2021/255 at annex point 6.6.1.3 does not count: it applies from 1 July 2021
      And Cellar's amendment of 2021/255 at annex point 6.1.4 does not count: it applies from 1 March 2022
      But Cellar's amendment of 2021/255 at annex point 6.8.5.7 counts

    Example: The viewer finds a repeal on the earlier text
      Given the two texts of 29 February 2016 and of 1 January 2026
      Then the viewer finds Cellar's repeals of 2017/815 at annex point 6.5.5 and annex point 6.5.6 on the earlier text

    Example: A replacement of a point that the two texts have at different places
      Given the two texts of 2 July 2020 and of 15 March 2021
      Then the viewer finds Cellar's replacement of 2021/255 at annex point 6.8.3.7 at "anx/pnt_6.8.3.7" and "anx/pnt_6.8.3/list_1/pnt_6.8.3.7"

    Example: A repeal of a point that the earlier text does not have at this time
      Given the two texts of 15 November 2015 and of 15 March 2021
      Then the viewer finds Cellar's repeal of 2021/255 at annex point 6.8.5.5 in point 6.8.5.5 of the later text

  # The decisions of the viewer

  @principle:days-from-cellar
  Rule: the-parts-of-an-amending-act · The parts of an amending act
    # @start region="the-parts-of-an-amending-act"
    The parts of an amending act are its changes, grouped by the day from which they apply. The
    parts are in the order of their days. The changes for which the data gives no one day are one
    part, and it is last.
    # @end

    Example: An act that applies from more than one day
      Given the act 2015/1998 as Cellar has it
      Then 2021/255 changes the act on 11 March 2021, 15 March 2021, 1 July 2021 and 1 March 2022
      And on 1 January 2026, the parts of 2021/255 are, by the day from which they apply:
        | day           | changes |
        | 11 March 2021 | 31      |
        | 15 March 2021 | 2       |
        | 1 July 2021   | 3       |
        | 1 March 2022  | 3       |

    Example: Changes for which the data gives no one day
      Given the act 767/2008 as Cellar has it
      Then a clause of 2021/1134 sets one more day that Cellar does not give
      And 2021/1134 applies from more than one day: 2 August 2021, 3 August 2022 and 3 August 2023
      And on 1 January 2026, the parts of 2021/1134 are, by the day from which they apply:
        | day           | changes |
        | 2 August 2021 | 16      |
        | 3 August 2022 | 16      |
        | 3 August 2023 | 2       |
        | no one day    | 126     |

  @principle:where-a-change-shows
  @principle:days-from-cellar
  Rule: the-days-of-a-change-of-a-provision · The days that give the state of a change of a provision
    # @start region="the-days-of-a-change-of-a-provision"
    The state of a change in the history of a provision comes from these days:
    - A change that Cellar annotates: the days that Cellar gives for its place.
    - A deletion that Cellar does not annotate at the deleted provision: the days that Cellar gives
      for the changes of its act at the provisions that hold the deleted provision. If no such
      change has a place that the text has, the days of a change at a place that the text does not
      have. The provision of the text that holds that place must hold the deleted provision.
    - An act that the text tags the provision with, with no change there: no day. It has the state
      of the act as a whole.
    # @end

    Example: A change that Cellar annotates
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar gives 2 August 2021 for the change of 2021/1134 at article 45
      And in the text of 12 October 2025, the acts that changed article 45 include 2021/1134
      And in this history, the change of 2021/1134 at article 45 applies from 2 August 2021

    Example: A deletion that Cellar does not annotate at the deleted provision
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 12 October 2025, the acts that changed the deleted article 4 point 1 point (b) are, newest first, 810/2009
      And the text tags it with 810/2009, which deleted it
      And Cellar names no change of 810/2009 there
      And the deletion applies from 5 April 2010, the day of the change of 810/2009 at article 4.1

    Example: A deletion that Cellar annotates only at the appendix that holds it
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 1 January 2026 keeps annex chapter 3 appendix 3-B indent 3, deleted by 2025/920
      And in the text of 1 January 2026, the acts that changed the deleted annex chapter 3 appendix 3-B indent 3 are, newest first, 2025/920
      And Cellar names no change of 2025/920 there
      And the deletion applies from 21 May 2025, the day of the change of 2025/920 at annex chapter 3 appendix 3-B Text

    Example: An act that the text tags the provision with
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then in the text of 12 October 2025, the acts that changed article 10 paragraph 1 point (k) include 2017/2226
      And the text tags it with 2017/2226, which Cellar names no change of there
      And on 1 January 2020, 2017/2226 has a state that is not known
      And on 1 January 2020, the tag of 2017/2226 in this history has a state that is not known

  # Reason: the viewer cannot tell what an amendment of an unknown type did to the text.
  @principle:the-codes-of-cellar
  Rule: an-unknown-type-changes-no-words · An amendment of an unknown type changes no words
    # @start region="an-unknown-type-changes-no-words"
    Cellar's type of an amendment tells if the amendment changes the words of the text:
    - A replacement, an addition, a deletion, a repeal or an amendment changes the words.
    - An extension, a suspension or a deferral changes no words.
    - The type "TXT" changes the words.
    - An amendment with no type at a location with "DEVIENT" changes the words.
    - Each other type changes no words.
    # @end

    # Cellar types this amendment as "M".
    Example: An amendment of the annex with the type of an amendment
      Given the act 185/2010 as Cellar has it
      Then Cellar's amendment of 1082/2012 at annex changes words in English

    # Cellar types this amendment as "TXT". Its Article 1 amends the annex of 185/2010.
    Example: An amendment of the annex with the type "TXT"
      Given the act 185/2010 as Cellar has it
      Then Cellar's amendment of 173/2012 at annex changes words in English

    # Cellar types this amendment as "TXT".
    Example: An amendment of a point with the type "TXT" that the text tags
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar's amendment of 610/2013 at article 12 2.A.iv) changes words in English
      And in the text of 3 August 2021, the acts that changed article 12 paragraph 2 point (a) point (iv) include 610/2013

    # Cellar gives no type for these 3 amendments. 1526/1998 says "Article 2 shall become Article 1(3)".
    Example: A renumbering with no type
      Given the act 752/1993 as Cellar has it
      Then Cellar's renumberings of 1526/1998 change words in English

    # Cellar types this amendment as "P". 1257/2010 extends the derogation of Article 2.
    Example: An extension
      Given the act 920/2005 as Cellar has it
      Then Cellar's amendment of 1257/2010 at article 2 P1 changes no words in English

    # Cellar types this amendment as "S".
    Example: A suspension
      Given the act 331/2005 as Cellar has it
      Then Cellar's amendment of 944/2005 at article 1.1 changes no words in English

    # Cellar types this amendment as "SP".
    Example: A suspension in part
      Given the act 318/2007 as Cellar has it
      Then Cellar's amendment of 1219/2008 at annex 5 changes no words in English

    # Cellar types this amendment as "T". The act is the Act of Accession of 2003 (12003TN07/05/B).
    # Cellar's day "until" is 2009/04/31, which is not a day: the viewer reads it as no day.
    Example: A deferral
      Given the act Directive 2002/53 as Cellar has it
      Then Cellar's amendment at CY changes no words in English

    # Cellar types this amendment as "D", a derogation.
    Example: A type that is not in the list
      Given the act 958/2006 as Cellar has it
      Then Cellar's amendment of 1263/2006 at article 12.2 changes no words in English
