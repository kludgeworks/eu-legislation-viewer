# SPDX-License-Identifier: MIT
Feature: What the summary and the legend of a comparison say
  The summary says how many provisions are different, and names the act that made them if one act
  made them all. The legend names the edits that the page shows.

  Rule: act-that-made-each-difference · The act that made each difference
    # @start region="act-that-made-each-difference"
    If one known act made each difference, the summary names it. If a difference has no known act,
    or more than one act made the differences, the summary names no act.
    # @end

    Example: One act made each difference
      Given the page shows these differences
        | type     | inserted words | deleted words | made by  |
        | changed  | 3              | 1             | 2026/449 |
        | inserted | 12             | 0             | 2026/449 |
      Then the summary names 2026/449

    Example: Two acts made the differences
      Given the page shows these differences
        | type    | inserted words | deleted words | made by  |
        | changed | 3              | 1             | 2026/449 |
        | changed | 2              | 0             | 2019/103 |
      Then the summary names no act

    Example: Two acts made one difference together
      Given the page shows these differences
        | type    | inserted words | deleted words | made by               |
        | changed | 3              | 1             | 2019/103 and 2019/1583 |
      Then the summary names no act

    Example: One difference has no known act
      Given the page shows these differences
        | type    | inserted words | deleted words | made by      |
        | changed | 3              | 1             | 2026/449     |
        | deleted | 0              | 40            | no known act |
      Then the summary names no act

  Rule: legend-names-the-edits-shown · The legend names only the edits that the page shows
    # @start region="legend-names-the-edits-shown"
    The legend names inserted words, deleted words and the words of a correction, each only if the
    page shows some. An inserted occurrence shows all its words inserted, and a deleted occurrence
    shows all its words deleted. The inserted and deleted words of a correction count only as the
    words of a correction.
    # @end

    Example: Only inserted words
      Given the page shows these differences
        | type    | inserted words | deleted words | made by  |
        | changed | 3              | 0             | 2026/449 |
      Then the legend shows
        | inserted words | deleted words | a correction |
        | yes            | no            | no           |

    Example: Inserted and deleted words
      Given the page shows these differences
        | type    | inserted words | deleted words | made by  |
        | changed | 3              | 2             | 2026/449 |
      Then the legend shows
        | inserted words | deleted words | a correction |
        | yes            | yes           | no           |

    Example: An inserted occurrence and a deleted occurrence
      Given the page shows these differences
        | type     | inserted words | deleted words | made by  |
        | inserted | 0              | 0             | 2026/449 |
        | deleted  | 0              | 0             | 2019/103 |
      Then the legend shows
        | inserted words | deleted words | a correction |
        | yes            | yes           | no           |

    Example: A correction
      Given the page shows these differences
        | type    | inserted words | deleted words | made by                   |
        | changed | 1              | 1             | Corrigendum 1 to 2017/815 |
      Then the legend shows
        | inserted words | deleted words | a correction |
        | no             | no            | yes          |

    Example: A correction with inserted words, and an amendment with deleted words
      Given the page shows these differences
        | type    | inserted words | deleted words | made by                   |
        | changed | 4              | 0             | Corrigendum 1 to 2017/815 |
        | changed | 0              | 2             | 2026/449                  |
      Then the legend shows
        | inserted words | deleted words | a correction |
        | no             | yes           | yes          |

  Rule: each-occurrence-one-time · Each occurrence of the later text one time
    # @start region="each-occurrence-one-time"
    The Differences view places each occurrence of the later text one time, in the order of the
    text. It places the occurrence in one of these ways:
    - as a difference
    - as the opening of an occurrence that holds differences
    - in the occurrences that are the same in the two texts, which a fold holds
    # @end

    Example: The text of 22 March 2026 against the text of 1 January 2026
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      Then the Differences view places each occurrence of the later text one time, in the order of the text

    Example: A point that is different, the point that holds it, and two points that are the same
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      Then the Differences view places point 1.2.2.2 point (b) as a difference
      And the Differences view places point 1.2.2.2 as the opening of an occurrence
      And the Differences view places point 1.2.2.2 point (a) in a fold
      And the Differences view places point 1.2.2.1 in a fold

    Example: The opening of the point that holds the first difference
      Given the comparison of the texts of 2015/1998 of 22 March 2026 and of 1 October 2026
      Then the Differences view places point 8.1.2.3 as the opening of an occurrence
      And the opening of point 8.1.2.3 shows "8.1.2.3" and "The following means or method of screening, either individually or in combination, shall be applied:"

    Example: The text of 1 October 2026 against the text of 22 March 2026
      Given the comparison of the texts of 2015/1998 of 22 March 2026 and of 1 October 2026
      Then the Differences view places each occurrence of the later text one time, in the order of the text
