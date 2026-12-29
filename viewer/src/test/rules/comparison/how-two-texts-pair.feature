# SPDX-License-Identifier: MIT
@principle:how-parts-pair
Feature: How the occurrences of two texts pair
  A comparison first finds which occurrence of the later text is which occurrence of the earlier
  text: the pairing. Then it compares each pair. It shows an occurrence of the later text that
  pairs with none as inserted. It shows an occurrence of the earlier text that pairs with none as
  deleted.

  Rule: siblings-pair-by-place · Occurrences pair by their place in the occurrence around them
    # @start region="siblings-pair-by-place"
    Two occurrences pair with their siblings: the occurrences in two occurrences that pair. With its
    siblings, an occurrence pairs by its place in the occurrence around it, if these conditions are
    correct:
    - No tag of a renumbering gave it a new number.
    - It does not pair with a kept deletion.

    The place of the occurrence around it does not count. So the occurrences in a renumbered
    occurrence, or in an occurrence that moved, pair.

    The words of the occurrence do not count. So an occurrence that an act replaced where it is
    pairs with what it was. It shows as changed, with its own number, not as deleted and inserted.
    # @end

    Example: The points of a point that moved
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 15 March 2021
      Then point 6.8.3.6 point (a) of the later text pairs with point 6.8.3.6 point (a) of the earlier text

    Example: A point that an act replaced
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      When the reader examines the difference at the changed point 9.1.3.1
      Then the point has the same place in the two texts
      And its tags name 2026/449, which replaced it

  Rule: kept-deletion-pairs-first · A kept deletion pairs first
    # @start region="kept-deletion-pairs-first"
    A later text can keep an occurrence that an act deleted, and also have a live occurrence with
    the same number. The occurrence of the earlier text with that number pairs with the kept
    deletion, not with the live occurrence. So the comparison shows the occurrence of the earlier
    text as deleted. If no other rule pairs the live occurrence, the comparison shows it as
    inserted.

    This rule is not for an earlier text that also keeps the deletion. Then the live occurrence of
    the earlier text pairs with the live occurrence of the later text.
    # @end

    Example: A point that an act deleted, and a point with the same number that a later act inserted
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 1 January 2026
      Then the later text keeps point 6.1.3, deleted by 2019/103
      And the later text also has a live point 6.1.3
      And point 6.1.3 of the earlier text pairs with the kept deletion
      And point 6.1.3 of the earlier text has no pair in the later text
      And point 6.1.3 of the later text has no pair in the earlier text

    Example: The two texts keep the deletion
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      Then point 6.1.3 of the earlier text does not pair with the kept deletion
      And point 6.1.3 of the later text pairs with point 6.1.3 of the earlier text

  Rule: renumbered-occurrence · A renumbered occurrence pairs by its words
    # @start region="renumbered-occurrence"
    A tag of a renumbering can give an occurrence a new number. That occurrence pairs with the
    earlier occurrence of a different number that says the same or is alike, without its number and
    its heading.
    The pairs keep their order. So a point inserted before renumbered points pairs with none, and
    the points after it pair with what they were.
    # @end

    Example: A point inserted before renumbered points
      Given the texts of the Council Resolution on a Model Agreement for a Joint Investigation Team of 28 January 2022 and of 29 April 2026
      Then point 12 of the later text has no pair in the earlier text
      And point 13 of the later text pairs with point 12 of the earlier text
      And point 14 of the later text pairs with point 13 of the earlier text
      And point 15 of the later text pairs with point 14 of the earlier text

    Example: An act renumbers a point and also changes its words
      Given the texts of 22019A1114(01) of 19 April 2022 and of 1 January 2023
      Then annex B(a) point 4 of the later text pairs with annex B(a) point 5 of the earlier text

  Rule: moved-occurrence · An occurrence that moved
    # @start region="moved-occurrence"
    An occurrence can move into the occurrence before it or out of it. It pairs by number.
    Those without numbers pair there if their words are alike.

    An occurrence can pair at a different place by number and alike words, in the nearest
    occurrences around the two that pair. It pairs with nothing else. Without a number, it pairs
    there only if each occurrence around it pairs. If two or more can pair, none pairs.

    Occurrences without a pair can pair by words of 30 or more characters that appear one time in
    them in each text. Type and number must agree.
    A list item can keep its position if letters change to Roman numerals.
    An occurrence without a number, other than a definition, pairs by words only in provisions
    with the same number.

    Words are alike if half or more of all their words are in the two.
    # @end

    Example: A point that moved into the point before it
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      Then point 12.4.2.1 of the later text pairs with point 12.4.2.1 of the earlier text

    Example: An article that moved out of the section that held it
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      Then article 111 of the later text pairs with article 111 of the earlier text

    Example: A point that moved does not pair with a point of a different number
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      Then article 66 paragraph 2 point (c) point (iii) of the later text has no pair in the earlier text

    Example: A point that moved to a different place, into a list of the point before it
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 15 March 2021
      Then point 6.8.3.6 of the later text pairs with point 6.8.3.6 of the earlier text

    Example: A point that moved to a different place, with more than half of its words the same
      Given the comparison of the texts of 2015/1998 of 7 June 2017 and of 15 March 2021
      Then point 6.8.3.6 of the later text pairs with point 6.8.3.6 of the earlier text

    Example: A level without a number moves into a level without a number
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      Then the occurrence "anx/level_ATTACHMENT-6-F/level_1/level_3" pairs with "anx/level_ATTACHMENT-6-F/level_3"

    Example: A definition does not pair at a different place in a new point
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      Then the occurrence "anx/anx_XII/pnt_3/pnt_3.3/pnt_1.4.3/pnt_i/def_8" of the second text has no pair

    Example: An amended point moves into a new level
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      Then point 12.9.3.14 of the later text pairs with point 12.9.3.14 of the earlier text
      And point 12.9.3.15 of the later text pairs with point 12.9.3.15 of the earlier text

    Example: An act deletes a point and uses its words in a different point
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 7 June 2017
      Then point 12.7.1.3 point (a) of the later text has no pair in the earlier text

    Example: A different provision uses the words of an earlier point
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 7 June 2017
      Then point 6.8.5.4 point (b) of the later text has no pair in the earlier text

    Example: A list changes from letters to Roman numerals
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 19 June 2011
      Then the occurrence "anx/anx_II/level_1/pnt_2/pnt_2.5/pnt_2.5.10/pnt_v" pairs with "anx/anx_II/pnt_2.5.10/pnt_e"

    Example: An occurrence without a number has no pair by words in a provision with a different number
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 19 June 2011
      And the unnumbered occurrences "anx/anx_II/pnt_2.5.11/pnt_e/idt_5" and "anx/anx_II/level_1/pnt_2/pnt_2.5/pnt_2.5.11/pnt_vi/idt_2" have the same words in provisions with different numbers
      Then the occurrence "anx/anx_II/level_1/pnt_2/pnt_2.5/pnt_2.5.11/pnt_vi/idt_2" of the second text has no pair

    Example: A definition pairs by its long, unique words
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      Then the unique words "pressure in gaseous fuel tank after the operating cycle in pa;" pair occurrences "anx/anx_XII/pnt_3/pnt_3.3/qstr_1/list_2/def_11" and "anx/anx_XII/pnt_3/pnt_3.3/pnt_1.4.3/pnt_i/list_2/def_3"

    Example: The conditions are correct for two points, for a point that moved to a different place
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 16 February 2020
      Then point 6.8.5.1 point (a) of the later text has no pair in the earlier text

    Example: A point that moved to a different place, with less than half of its words the same
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 15 March 2021
      And the comparison does not read the replacements in Cellar
      Then point 6.8.3.7 of the later text has no pair in the earlier text

    Example: A point that moved in its annex, while a different annex deleted a point of the same number
      Given the comparison of the texts of 692/2008 of 16 May 2016 and of 27 July 2017
      Then annex XVIII point 3.2.12.2.1.11 of the later text pairs with annex XVIII point 3.2.12.2.1.11 of the earlier text
      And annex I appendix 3 point 3.2.12.2.1.11 of the earlier text has no pair in the later text

  # Reason: Cellar records one replacement for the two, so they are one provision with new words.
  Rule: replaced-occurrence-pairs-by-number · An occurrence that an act replaced at a different place
    # @start region="replaced-occurrence-pairs-by-number"
    An occurrence that moved to a different place pairs by its number also if its words are not
    alike. One replacement in Cellar must be at the earlier occurrence and at the later occurrence.
    # @end

    Example: A point that an act replaced and moved into the list of the point before it
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      When the comparison also reads the replacements in Cellar
      Then point 6.8.3.7 of the later text pairs with point 6.8.3.7 of the earlier text

  Rule: level-merged-into-the-one-before · A level merged into the level before it
    # @start region="level-merged-into-the-one-before"
    A level without a number can merge into the level before it. Then the occurrences in it
    pair with those in that level by number, or by alike words if they have no numbers.
    # @end

    Example: An occurrence without a number that moved out of the occurrence before it
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 15 March 2021
      Then appendix 5-A indent 1 of the later text pairs with appendix 5-A indent 1 of the earlier text

    Example: A point of a level that merged into the level before it pairs by its number
      Given the texts of 2015/1998 as adopted and of 1 October 2026
      Then the occurrence "anx/level_ATTACHMENT-11-A/pnt_e" pairs with "anx/level_ATTACHMENT-11-A/level_1/pnt_e"

    Example: A point with a number does not merge into the point before it
      Given the texts of 2015/1998 as adopted and of 1 October 2026
      Then point 12.7.1.3 point (a) of the later text has no pair in the earlier text

  Rule: blocks-pair-with-what-they-were · Blocks pair with what they were
    # @start region="blocks-pair-with-what-they-were"
    In a changed occurrence, the blocks that say the same pair first. Then the blocks that are
    alike pair. So a changed block pairs with the block that it was, not with a block inserted
    before it.

    Then the blocks of the same type that do not pair yet pair in their order. So a number pairs
    with the number that it was, also if the two are not alike.
    # @end

    Example: Two blocks inserted before a changed block
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      When the reader examines the difference at the changed point 9.1.3.1
      Then its blocks show, in order: "the same, inserted, inserted, changed"

    Example: A number that is not alike pairs in order with the number that it was
      Given the texts of the Council Resolution on a Model Agreement for a Joint Investigation Team of 28 January 2022 and of 29 April 2026
      When the reader reads the difference at the changed point 13
      Then it inserts "13" immediately after "12"

  Rule: table-row-by-row · A table compares row by row
    # @start region="table-row-by-row"
    A table is not one run of words. It compares row by row, so a row inserted or deleted whole
    shows as a row.
    # @end

    Example: Rows of a table replaced
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 16 February 2020
      When the reader examines the difference at the changed appendix 6-C4 part 3
      Then its rows show, in order: "deleted, deleted, deleted, deleted, inserted, inserted, inserted"

  # The decisions of the viewer

  Rule: local-number-refers-to-its-provision · A local number refers to the provision that contains it
    # @start region="local-number-refers-to-its-provision"
    An occurrence that moved to a different place pairs by number only if the two numbers cite the
    same provision. So the numbered provisions around the two must have the same numbers, until two
    of them pair. A dotted number, for example 6.8.3.6, is not local. The provisions around a
    definition do not count.
    # @end

    Example: A point (b) in a point with a different number
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 7 June 2017
      Then point 6.8.5.4 point (b) of the later text has no pair in the earlier text

    Example: A point with a dotted number that moved to a different place
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 15 March 2021
      Then point 6.8.3.6 of the later text pairs with point 6.8.3.6 of the earlier text

    Example: A definition that moved into a point with a different number
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      Then the unique words "pressure in gaseous fuel tank after the operating cycle in pa;" pair occurrences "anx/anx_XII/pnt_3/pnt_3.3/qstr_1/list_2/def_11" and "anx/anx_XII/pnt_3/pnt_3.3/pnt_1.4.3/pnt_i/list_2/def_3"

  Rule: unnumbered-occurrence-moves-by-its-eid · An occurrence without a number moves by its eId
    # @start region="unnumbered-occurrence-moves-by-its-eid"
    At a different place, an occurrence without a number pairs by number only with an occurrence
    that has the same last part of its eId.
    # @end

    Example: A level without a number moves into a level, and its eId ends the same
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      Then the occurrence "anx/level_ATTACHMENT-6-F/level_1/level_3" pairs with "anx/level_ATTACHMENT-6-F/level_3"
