# SPDX-License-Identifier: MIT
Feature: The neighbours of a difference
  The Synopsis shows the occurrences near a difference that are the same in the two texts: the
  neighbours. Each neighbour says which act last made it as it is.

  @principle:where-a-change-shows
  @principle:a-corrigendum-corrects
  @principle:days-from-cellar
  Rule: last-change-of-a-neighbour · What last made a neighbour as it is
    # @start region="last-change-of-a-neighbour"
    Next to a neighbour, the Synopsis says what last made it as it is. That is the act that its tags
    name and that was last. A corrigendum corrects and does not change the act, so it does not
    count. If the tags name no such act, the neighbour is as
    in the original act. Its date comes from the dates of that act, or of the original act.
    # @end

    Example: The act that the texts include last, of the acts of the tags
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 31 December 2021
      When the reader asks what last changed the neighbour point 11.1.12
      Then 2020/910 last changed it: replaced, dated from 2 July 2020

    Example: A neighbour without tags of its own, in a point that an act replaced whole
      Given the comparison of the texts of 2015/1998 of 22 March 2026 and of 1 October 2026
      When the reader asks what last changed the neighbour point 1.2.2.3 point (a)
      Then 2026/449 last changed it: replaced, dated from 22 March 2026

    Example: A provision with no tag of an amending act is as in the original act
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 31 December 2021
      When the reader asks what last changed the neighbour article 1
      Then it is as in the original act, dated from 1 February 2016

    Example: A corrigendum does not count
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      When the reader asks what last changed the neighbour article 162 paragraph 3
      Then it is as in the original act, dated from 17 July 2013
