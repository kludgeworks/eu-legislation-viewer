# SPDX-License-Identifier: MIT
Feature: Who made a change, and from when
  What the sidenote of a difference says: which act made the change, in which order, and from
  when it applies.

  The occurrence around an occurrence is the occurrence that holds it. A text keeps the levels of an
  annex one after the other, but a level is in the level above it. For example, in 2015/1998,
  Attachment 3-B holds its level "Aircraft security".

  @principle:acts-between-the-texts
  Rule: only-acts-between-the-texts · An act that the earlier text includes
    # @start region="only-acts-between-the-texts"
    The sidenote reads these sources:
    - the tags of the occurrence in the later text
    - Cellar's amendments of the occurrence

    A source can name an act that the earlier text includes. The sidenote does not name that act
    if no date of the act is after the earlier day.
    # @end

    Example: A tag names an act that the earlier text includes
      Given the comparison of the texts of 2015/1998 of 31 December 2021 and of 1 January 2026
      And the difference at the changed appendix 3-B indent 8
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of       | modification | acts      |
        | 4 April 2022  | amended      | 2022/421  |
        | 26 May 2024   | amended      | 2024/1255 |
        | 21 May 2025   | amended      | 2025/920  |
      But the sidenote does not name 2019/413

    Example: A tag names an act that the earlier text includes, with a date after the earlier day
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 2 July 2020
      And the changed difference with eId "anx/level_ATTACHMENT-3-B/level_1/level_1/idt_10"
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of      | modification | acts     |
        | 1 April 2020 | amended      | 2020/111 |

  Rule: tags-of-a-cell-and-a-row · The tags of a cell and of a row of a table
    # @start region="tags-of-a-cell-and-a-row"
    A cell or a row of a table that is different has tags. The own tags of a cell are the tags in
    the cell. The own tags of a row are the tags on the row. A row without tags on it, that has one
    cell with tags, gets the tags of that cell.

    A cell or a row without tags gets those of the nearest part around it that has some. These parts
    are its row, its table, and then the occurrence that holds the table. The tags of that
    occurrence are those of its words that are not in its tables.
    # @end

    Example: A cell has a tag of its own
      Given the comparison of the texts of 2018/2019 of 20 February 2025 and of 23 June 2025
      And the difference at the changed annex point 1
      When the reader asks which acts made each cell and row
      Then the cell in row 5, column 2 shows these steps
        | text of      | modification | acts      |
        | 23 June 2025 | replaced     | 2025/1088 |

    Example: A row without tags on it gets the tags of its one cell with tags
      Given the comparison of the texts of 2018/2019 of 20 February 2025 and of 23 June 2025
      And the difference at the changed annex point 1
      When the reader asks for the tags of row 5
      Then the tags of the row are
        | act       | modification | taken from |
        | 2025/1088 | replaced     |            |

    Example: A row without tags gets the tag of its table
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      And the difference at the changed annex I appendix 6 point 1
      When the reader asks which acts made each cell and row
      Then row 27 shows these steps
        | text of      | modification | acts     |
        | 5 March 2014 | inserted     | 136/2014 |

    Example: A cell without tags gets the tag of the occurrence that holds the table
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      And the difference at the changed annex I point 2.4.1
      When the reader asks which acts made each cell and row
      Then the cell in row 3, column 2 shows these steps
        | text of      | modification | acts     |
        | 5 March 2014 | replaced     | 136/2014 |

    Example: The tags of a point do not include the tags in its table
      Given the comparison of the texts of 692/2008 of 4 February 2015 and of 1 January 2016
      And the difference at the changed annex I point 2.4.1
      Then the tags of the difference are
        | act      | modification | taken from |
        | 136/2014 | replaced     |            |
        | 136/2014 | inserted     |            |
      When the reader asks which acts made each cell and row
      Then row 7 shows these steps
        | text of        | modification | acts     |
        | 1 January 2016 | inserted     | 2016/427 |

  # Reason: the earlier text tags a deleted row or cell with the acts that made it, not with the act
  # that deleted it.
  @principle:where-a-change-shows
  Rule: who-deleted-an-occurrence · Who deleted an occurrence
    # @start region="who-deleted-an-occurrence"
    The later text does not have a deleted occurrence, so the occurrence has no tags of its own that
    tell which act deleted it. Other tags can tell it:
    - the tag of the kept deletion, if the later text keeps the occurrence
    - else the tag of an act that replaced the whole occurrence around it

    If none of the two applies, no tag names the act.

    The same applies to a deleted row or cell of a table. The tags of its table and of its
    occurrence in the later text tell which act deleted it. A table that only the earlier text has
    gives no tags.
    # @end

    Example: The later text keeps the deleted point, with the tag of the act that deleted it
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      And the difference at the deleted article 67 paragraph 1 point (e)
      Then the tags of the difference are
        | act                 | modification | taken from |
        | Directive 2024/1619 | deleted      |            |

    Example: An act replaced the point around it whole
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      And the difference at the deleted point 12.4.2.1 point (d)
      Then the tags of the difference are
        | act      | modification | taken from   |
        | 2026/449 | replaced     | point 12.4.2.1 |

    Example: An act replaced whole the level of an annex that holds a deleted level
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      Then 2019/413 deleted each of these levels, by its tag on the level around it
        | level 1 in level 1 of Attachment 3-B |
        | level 1 in level 1 of Attachment 4-B |
        | level 2 of Attachment 6-F            |

    Example: Nothing in the later text names the act
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 19 June 2011
      And the deleted difference with eId "anx/anx_XIII/app_2/level_2"
      Then the difference has no tags

    Example: An act replaced the point around a deleted table whole
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      And the difference at the changed annex XII point 3.3
      When the reader asks which acts made each cell and row
      Then the deleted row 1 of table 1 shows these steps
        | text of      | modification | acts     |
        | 5 March 2014 | deleted      | 136/2014 |

  @principle:tags-and-cellar
  Rule: tags-else-cellar · The tags, else Cellar, name the acts
    # @start region="tags-else-cellar"
    For each text, the tags tell which acts the sidenote names. Cellar names the acts of a text only
    if no tag names an act of that text.
    # @end

    Example: Cellar also names an act of the text that the tag names
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 1 October 2026
      And the difference at the inserted point 6.0.4
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of       | modification | acts     |
        | 15 March 2021 | inserted     | 2021/255 |
      But the sidenote does not name 2019/413

    Example: Cellar names one act
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      And the difference at the deleted point 9.1.3.6
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of       | modification | acts     |
        | 22 March 2026 | deleted      | 2026/449 |

    Example: A tag names the act that replaced a point and moved it into a list
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 31 December 2021
      And the changed difference with eId "anx/pnt_6.8.3/list_1/pnt_6.8.3.7"
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of       | modification | acts     |
        | 15 March 2021 | replaced     | 2021/255 |
      But the sidenote does not name 2019/413

    Example: Cellar names two acts
      Given the comparison of the texts of 2015/1998 of 31 December 2021 and of 1 January 2026
      And the difference at the deleted point 6.5.4
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of     | modification | acts      |
        | 1 July 2022 | replaced     | 2022/1174 |
        | 26 May 2024 | deleted      | 2024/1255 |

  # Reason: Cellar records an amendment for an occurrence, not for a cell.
  @principle:tags-and-cellar
  Rule: tags-name-the-acts-of-a-cell · The tags name the acts of a cell or a row
    # @start region="tags-name-the-acts-of-a-cell"
    A cell or a row of a table gets no act from Cellar as the act that made its change. If no tag
    names an act for it, Cellar's acts for the occurrence are the acts of which one made the change.
    # @end

    Example: Cellar names an act for an occurrence, and no tag names an act for a row of its table
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 19 June 2011
      And the difference at the changed annex I appendix 4 part 2
      When the reader asks which acts made each cell and row
      Then the line of the occurrence shows these steps
        | text of      | modification | acts     |
        | 19 June 2011 | amended      | 566/2011 |
      And the line of row 1 names no act
      And the acts of which one made the change of row 1 are 566/2011

  Rule: acts-changed-together · Acts that changed an occurrence together
    # @start region="acts-changed-together"
    Acts with tags that say that they replaced the same occurrence changed it together. They are one
    step, in the first text that includes all of them.

    The same applies to a cell of a table. Acts that tag different cells in one text each changed
    their own cell.
    # @end

    Example: Two acts replaced a point together
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 31 December 2021
      And the difference at the changed point 11.1.2
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of          | modification | acts                  |
        | 2 July 2020      | replaced     | 2020/910              |
        | 31 December 2021 | replaced     | 2019/103 and 2019/1583 |

    Example: Two acts change different cells of one table in one text
      Given the comparison of the texts of 2018/2019 of 20 February 2025 and of 23 June 2025
      And the difference at the changed annex point 1
      When the reader asks which acts made each cell and row
      Then the cell in row 5, column 2 shows these steps
        | text of      | modification | acts      |
        | 23 June 2025 | replaced     | 2025/1088 |
      And the cell in row 29, column 2 shows these steps
        | text of      | modification | acts      |
        | 23 June 2025 | replaced     | 2025/1091 |

  @principle:no-guess
  Rule: no-act-named · If no data names the act
    # @start region="no-act-named"
    This rule applies if no tag and no amendment in Cellar names an act for a difference. The
    sidenote does not guess the act.

    The sidenote names the acts of which one made the change if the two conditions are correct:
    - Two or more acts that are not corrigenda are between the two texts of the comparison.
    - One text is the first text that includes each of these acts.

    It tells the reader that the data does not identify the act. If the conditions are not correct,
    the sidenote names no act.
    # @end

    Example: One text is the first text that includes two acts, and no data identifies the act
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 7 June 2017
      When the reader asks which acts made the differences that the data names no act for
      Then one of 2017/815 and 2017/837 made 1 difference, and the data does not identify the act

    Example: Two texts between the two texts of the comparison first include acts
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 4 June 2012
      When the reader asks which acts made the differences that the data names no act for
      Then the sidenote names no act for each of them

  @principle:no-guess
  Rule: first-text-with-the-change · The first text that has a change of no named act
    # @start region="first-text-with-the-change"
    The sidenote can name no act for a difference. It then names the first text
    that has the change, and the acts that this text consolidates. To find this text:
    1. Start at the text of the earlier day.
    2. Compare each text with the next text. Stop at the text of the later day.
    3. Skip a pair if the viewer did not make its two texts.
    4. Stop at the first pair that has the difference in its comparison. Its later text is the first
       text that has the change.
    # @end

    Example: The later text follows the earlier text
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 19 June 2011
      And the difference at the changed annex XIII point 3.4
      When the reader asks which acts made the change
      Then the sidenote names no act
      When the reader asks where the change first appears
      Then it first appears in the text of 19 June 2011, which consolidates 566/2011

    Example: The first pair of neighbouring texts that has the difference in its comparison
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 4 June 2012
      And the difference at the changed annex XIII point 3.4
      When the reader asks which acts made the change
      Then the sidenote names no act
      When the reader asks where the change first appears
      Then it first appears in the text of 19 June 2011, which consolidates 566/2011

    Example: The sidenote ignores a pair if the viewer did not make its two texts
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 4 June 2012
      And the viewer made only the texts of 19 June 2011 and 4 June 2012
      And the changed difference with eId "anx/anx_XV/app_1/pnt_2/level_1"
      When the reader asks which acts made the change
      Then the sidenote names no act
      When the reader asks where the change first appears
      Then it first appears in the text of 4 June 2012, which consolidates 459/2012

  # Reason: the occurrences in a changed occurrence are differences of their own.
  @principle:where-a-change-shows
  Rule: amendments-around-and-in-an-occurrence · Amendments of the occurrences around an occurrence and in it
    # @start region="amendments-around-and-in-an-occurrence"
    The amendments of an occurrence in Cellar include those of an occurrence around it. If the
    comparison shows the whole occurrence as inserted or deleted, they also include those of the
    occurrences in it. A changed occurrence does not get those of the occurrences in it.

    A point can have a number that puts it in a different point, while the text keeps it next to
    that point. That point counts as in the other point. An amendment of the words of the other
    point, for example of its text, is not an amendment of that point.
    # @end

    Example: A point gets the amendment of the point around it
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 16 February 2020
      And the difference at the inserted point 11.2.3.8 point (h)
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of     | modification | acts     |
        | 7 June 2017 | inserted     | 2017/815 |

    Example: A point that the text keeps next to its point gets that point's amendment
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 1 October 2026
      And the difference at the inserted point 12.14.1
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of         | modification | acts     |
        | 1 February 2019 | inserted     | 2019/103 |
        | 1 April 2023    | replaced     | 2023/566 |

    Example: An inserted point gets the amendments of the points in it
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 1 January 2026
      And the difference at the inserted point 6.8.7
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of       | modification | acts     |
        | 15 March 2021 | inserted     | 2021/255 |
        | 1 April 2023  | amended      | 2023/566 |

    Example: A changed point does not get the amendments of the points in it
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 16 February 2020
      And the difference at the changed point 12.0
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of          | modification | acts     |
        | 16 February 2020 | replaced     | 2020/111 |
      But the sidenote does not name 2019/103

    Example: A record for the text of a chapter is not an amendment of a point in the chapter
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 31 December 2021
      And the difference at the changed point 4.0.3
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of         | modification | acts     |
        | 1 February 2019 | replaced     | 2019/103 |

    Example: A record for the text of a chapter is not an amendment of a deleted point in the chapter
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 31 December 2021
      And the difference at the deleted point 6.1.3
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of          | modification | acts     |
        | 31 December 2021 | deleted      | 2019/103 |
      But the sidenote does not name 2019/413

  @principle:where-a-change-shows
  Rule: the-line-of-an-occurrence · The acts on the line of an occurrence
    # @start region="the-line-of-an-occurrence"
    The line of an occurrence names only the acts that changed its own words. An act that changed
    only a cell or a row of its tables is on the line of that cell or row. An act that changed the
    words and a cell or a row is on each of the two lines.
    # @end

    Example: The line of a point does not name the act that changed only rows of its table
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 1 January 2016
      And the difference at the changed annex I point 2.4.1
      When the reader asks which acts made each cell and row
      Then the line of the occurrence shows these steps
        | text of        | modification | acts     |
        | 1 January 2014 | amended      | 143/2013 |
        | 5 March 2014   | replaced     | 136/2014 |
      And the line of the occurrence does not name 2016/427
      And row 8 shows these steps
        | text of        | modification | acts     |
        | 1 January 2016 | inserted     | 2016/427 |

    Example: An act that changed the words of a point and cells of its table
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      And the difference at the changed annex I point 2.4.1
      When the reader reads the difference at the changed annex I point 2.4.1
      Then it inserts "XX"
      When the reader asks which acts made each cell and row
      Then the line of the occurrence shows these steps
        | text of        | modification | acts     |
        | 1 January 2014 | amended      | 143/2013 |
        | 5 March 2014   | replaced     | 136/2014 |
      And the cell in row 3, column 2 shows these steps
        | text of      | modification | acts     |
        | 5 March 2014 | replaced     | 136/2014 |

  @principle:a-corrigendum-corrects
  Rule: corrigendum-corrects · A corrigendum corrects
    # @start region="corrigendum-corrects"
    A difference that only corrigenda made is a correction, not an amendment. A difference that an
    amending act made, alone or together with a corrigendum, is not a correction. A difference that
    no known act made is also not a correction.
    # @end

    Scenario Outline: <case>
      Given a difference made by "<made by>"
      Then the difference <is> a correction

      Examples:
        | case                                         | made by                                                 | is     |
        | One corrigendum made it                      | Corrigendum 1 to 2017/815                               | is     |
        | Two corrigenda made it                       | Corrigendum 1 to 2017/815 and Corrigendum 4 to 2017/815 | is     |
        | An amending act made it with a corrigendum   | 2019/103 and Corrigendum 1 to 2017/815                  | is not |
        | An amending act made it                      | 2019/103                                                | is not |
        | No known act made it                         | no known act                                            | is not |

  Rule: one-step-for-each-text · One step for each text
    # @start region="one-step-for-each-text"
    The acts are in steps, one step for each text that first includes them, oldest first.
    The same applies to a cell and a row of a table.
    # @end

    Example: A point that one act inserted and a different act replaced
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 1 October 2026
      And the difference at the inserted point 12.14.1
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of         | modification | acts     |
        | 1 February 2019 | inserted     | 2019/103 |
        | 1 April 2023    | replaced     | 2023/566 |

    Example: A row that one act inserted and a different act replaced
      Given the comparison of the texts of 692/2008 of 4 June 2012 and of 4 February 2015
      And the difference at the changed annex III point 3.4
      When the reader asks which acts made each cell and row
      Then row 9 shows these steps
        | text of       | modification | acts     |
        | 2 August 2012 | inserted     | 630/2012 |
        | 5 March 2014  | replaced     | 136/2014 |

    Example: A cell that two acts replaced, one after the other
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 2 August 2012
      And the difference at the changed annex I point 2.4.1
      When the reader asks which acts made each cell and row
      Then the cell in row 6, column 1 shows these steps
        | text of       | modification | acts     |
        | 19 June 2011  | replaced     | 566/2011 |
        | 2 August 2012 | replaced     | 630/2012 |

  @principle:tags-and-cellar
  Rule: tagged-act-was-last · The act that the tags name was last
    # @start region="tagged-act-was-last"
    The act that the tags name was the last act to change the occurrence. So it comes after the acts
    that only Cellar names, also if an earlier text includes it.
    # @end

    Example: The tagged act comes after the acts that only Cellar names
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 4 February 2015
      And the difference at the changed annex I point 1.1
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of        | modification | acts                  |
        | 19 June 2011   | amended      | 566/2011              |
        | 4 June 2012    | amended      | 459/2012              |
        | 19 March 2013  | amended      | 171/2013              |
        | 1 July 2013    | amended      | 195/2013              |
        | 1 January 2014 | amended      | 143/2013              |
        | 5 March 2014   | replaced     | 630/2012 and 136/2014 |

  Rule: modification-of-each-step · The modification of each step
    # @start region="modification-of-each-step"
    A sidenote names each act with what the act did to the occurrence in its step: its
    modification. The first item that applies to the step gives its modification:
    1. corrected: the step of a corrigendum
    2. inserted: the first step of an inserted occurrence
    3. deleted: the last step of a deleted occurrence
    4. replaced or renumbered: a different step, as the act's tag says
    5. amended: a different step. The act inserted words in an occurrence that stays, or deleted
       words from it.

    The same applies to a cell and a row of a table. The first step of an inserted cell or row is
    "inserted". The last step of a deleted cell or row is "deleted".

    A step with more than one act has the modification of its first act.
    # @end

    Scenario Outline: <case>
      Given a difference where the later text <type> the occurrence
      And a step by "<by>" with a tag that says <tag>
      When the step is the <position> step of the difference
      Then the modification is <modification>

      Examples:
        | case                                                  | type     | by            | tag        | position | modification |
        | The first step of an inserted occurrence              | inserted | an act        | replaced   | first    | inserted     |
        | A later step of an inserted occurrence                | inserted | an act        | replaced   | last     | replaced     |
        | The last step of a deleted occurrence                 | deleted  | an act        | replaced   | last     | deleted      |
        | An earlier step of a deleted occurrence               | deleted  | an act        | renumbered | first    | renumbered   |
        | A step that replaced the occurrence                   | changed  | an act        | replaced   | only     | replaced     |
        | A step that renumbered the occurrence                 | changed  | an act        | renumbered | only     | renumbered   |
        | Words deleted from an occurrence still there          | changed  | an act        | deleted    | only     | amended      |
        | Words inserted in an occurrence still there           | changed  | an act        | inserted   | only     | amended      |
        | A corrigendum corrected the occurrence                | changed  | a corrigendum | replaced   | only     | corrected    |
        | A corrigendum, even in the first step of an insertion | inserted | a corrigendum | inserted   | first    | corrected    |

    Example: An inserted row
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      And the difference at the changed point 12.4.2.4
      When the reader asks which acts made each cell and row
      Then row 1 shows these steps
        | text of       | modification | acts     |
        | 15 March 2021 | inserted     | 2021/255 |

    Example: An inserted cell
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      And the difference at the changed annex XI point 2.3.3
      When the reader asks which acts made each cell and row
      Then the cell in row 1, column 2 shows these steps
        | text of      | modification | acts     |
        | 5 March 2014 | inserted     | 136/2014 |

    Example: A deleted row
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      And the difference at the changed annex XII point 3.3
      When the reader asks which acts made each cell and row
      Then the deleted row 1 of table 1 shows these steps
        | text of      | modification | acts     |
        | 5 March 2014 | deleted      | 136/2014 |

    Example: The last step of a deleted cell
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 2 August 2012
      And the difference at the changed annex I point 2.4.1
      When the reader asks which acts made each cell and row
      Then the deleted cell in row 5, column 8 shows these steps
        | text of       | modification | acts     |
        | 19 June 2011  | replaced     | 566/2011 |
        | 2 August 2012 | deleted      | 630/2012 |

    Example: A step with two acts
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 31 December 2021
      And the difference at the changed point 11.1.2
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of          | modification | acts                   |
        | 2 July 2020      | replaced     | 2020/910               |
        | 31 December 2021 | replaced     | 2019/103 and 2019/1583 |

    Example: A step with two acts that did different things
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 4 February 2015
      And the difference at the changed annex I point 1.1
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of        | modification | acts                  |
        | 19 June 2011   | amended      | 566/2011              |
        | 4 June 2012    | amended      | 459/2012              |
        | 19 March 2013  | amended      | 171/2013              |
        | 1 July 2013    | amended      | 195/2013              |
        | 1 January 2014 | amended      | 143/2013              |
        | 5 March 2014   | replaced     | 630/2012 and 136/2014 |

  @principle:no-guess
  Rule: modification-without-an-act · The modification if the data names no act
    # @start region="modification-without-an-act"
    If the data names no act for a difference, the modification tells what happened to the
    occurrence:
    - The later text inserted the occurrence: the modification is "inserted".
    - The later text deleted the occurrence: the modification is "deleted".
    - The two texts have the occurrence, with different words: the modification is "amended".

    The sidenote that names the first version with the change uses the same word.

    The same applies to a cell and a row of a table, also in an occurrence that the two texts have.
    An inserted row or cell is "inserted". A changed cell is "amended".
    # @end

    Scenario Outline: The later text <type> the occurrence
      Given a difference where the later text <type> the occurrence
      When the data names no act for the difference
      Then the modification is <modification>

      Examples:
        | type     | modification |
        | inserted | inserted     |
        | deleted  | deleted      |
        | changed  | amended      |

    Example: The first text with a change that the data names no act for
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 19 June 2011
      And the difference at the changed annex XIII point 3.4
      When the reader asks where the change first appears
      Then the sidenote gives the word amended for the change

    Example: An occurrence that the later text deleted, and that the data names no act for
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 19 June 2011
      And the deleted difference with eId "anx/anx_XIII/app_2/level_2"
      When the reader asks which acts made the change
      Then the sidenote names no act
      And the sidenote gives the word deleted for the change

    Example: A row that the data names no act for, in an occurrence that the two texts have
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 19 June 2011
      And the difference at the changed annex I appendix 4 part 2
      When the reader asks which acts made each cell and row
      Then the line of row 1 names no act
      And the line of row 1 says inserted

    Example: A cell that the data names no act for, in an occurrence that the two texts have
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 2 August 2012
      And the difference at the changed annex I point 2.4.1
      When the reader asks which acts made each cell and row
      Then the line of the cell in row 13, column 10 names no act
      And the line of the cell in row 13, column 10 says inserted
      And the line of the cell in row 15, column 8 names no act
      And the line of the cell in row 15, column 8 says amended

  @principle:days-from-cellar
  @principle:acts-between-the-texts
  Rule: act-named-for-a-part · An act that an earlier text includes, named for a later part
    # @start region="act-named-for-a-part"
    An earlier text can include an act. The act can change the text again when a later part of the
    act starts to apply. Then the sidenote names the act for the change. One of the dates of the
    act must be after the earlier day and not after the later day.

    The change applies from that date.
    # @end

    Example: A directive that applies in part from the day of the later text
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      And the difference at the inserted article 3 paragraph 1 point (9a)
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of         | modification | acts               |
        | 11 January 2026 | inserted     | Directive 2024/1619 |
      And the sidenote names Directive 2024/1619 for its part that applies from 11 January 2026

  # Reason: Cellar can list an act again for a later text, when a later part of the act applies.
  # Cellar's day cannot tell which amendments are of that part: it can be the day of the entry into
  # force of the act, or a day that a different act moved.
  @principle:acts-between-the-texts
  Rule: the-earlier-text-has-the-change · The earlier text has the change of an act
    # @start region="the-earlier-text-has-the-change"
    Cellar can name an act that the earlier text includes. If the earlier text tags the occurrence
    with that act, it has the act's change. Then the sidenote does not name the act from Cellar.
    # @end

    Example: A different act replaced a level after the act
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 31 December 2021
      And the changed difference with eId "anx/level_ATTACHMENT-5-A/level_1"
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of       | modification | acts     |
        | 15 March 2021 | replaced     | 2019/413 |
      But the sidenote does not name 2019/103

    Example: A different act deleted a level that the act replaced
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 31 December 2021
      And the deleted difference with eId "anx/level_ATTACHMENT-5-A/level_1/level_1"
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of       | modification | acts     |
        | 15 March 2021 | deleted      | 2019/413 |
      But the sidenote does not name 2019/103

    Example: The earlier text does not tag the occurrence with the act
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 31 December 2021
      And the difference at the deleted point 1.2.3.8
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of          | modification | acts     |
        | 31 December 2021 | deleted      | 2019/103 |

  @principle:the-codes-of-cellar
  Rule: modification-from-cellar · The modification that Cellar gives
    # @start region="modification-from-cellar"
    If the text has no tag for an act, Cellar gives the act's amendment of the occurrence a role.
    The role tells what the act did:
    - a replacement replaced the occurrence
    - an addition inserted it
    - a deletion or a repeal deleted it
    - an amendment amended it
    # @end

    Scenario Outline: Cellar's code <code>
      When Cellar types the amendment with the code <code>
      Then the modification is <modification>

      Examples:
        | code   | role             | modification |
        | R      | replacement      | replaced     |
        | R/PART | part replacement | replaced     |
        | J      | addition         | inserted     |
        | C      | completion       | inserted     |
        | DEL    | deletion         | deleted      |
        | SU     | abolition        | deleted      |
        | A      | repeal           | deleted      |
        | AP     | partial repeal   | deleted      |
        | M      | amendment        | amended      |

  # Reason: a consolidated text can still print an occurrence that an act deleted. For example, the
  # texts of 2015/1998 from 2020 to 2021 print points 6.5.5 and 6.5.6, which 2017/815 deleted.
  @principle:where-a-change-shows
  Rule: act-changes-only-what-the-law-has · An act changes only what the law has
    # @start region="act-changes-only-what-the-law-has"
    An act can change an occurrence only while the law has the occurrence: until the act that
    deleted it, as Cellar records it. An act that changes the occurrence around a deleted occurrence
    after the deletion did not change the deleted occurrence. The later text can keep a deleted
    provision with the number of a live provision. Then an act changes the live provision only from
    the act that inserted it. The deletion of the kept provision is not a change of the live
    provision.
    # @end

    Example: A point that an act deleted gets no later amendment of the point around it
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 1 January 2026
      And the difference at the deleted point 6.5.5
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of     | modification | acts     |
        | 7 June 2017 | deleted      | 2017/815 |

    Example: A deleted point gets no amendment of a later point with the same number
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 1 January 2026
      And the difference at the deleted point 6.1.3
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of         | modification | acts     |
        | 1 February 2019 | deleted      | 2019/103 |

    Example: A live point gets no amendment from before its insertion
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 1 January 2026
      And the difference at the inserted point 6.1.3
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of     | modification | acts      |
        | 1 July 2022 | inserted     | 2022/1174 |
      And the later text keeps point 6.1.3, deleted by 2019/103

    Example: A live article does not get the deletion of a kept article with the same number
      Given the comparison of the texts of 2020/466 of 2 June 2020 and of 2 February 2021
      And the difference at the inserted article 3
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of         | modification | acts    |
        | 2 February 2021 | inserted     | 2021/83 |
      And the later text keeps article 3, deleted by 2020/1087
      But the sidenote does not name 2020/1087

  @principle:how-parts-pair
  Rule: the-same-cell-in-each-text · The same cell in each text
    # @start region="the-same-cell-in-each-text"
    The cells of two rows pair by their column while the two rows have the same number of cells.
    Else the cells pair by their words, as blocks pair with what they were.
    # @end

    Example: A cell keeps its column while its row has the same number of cells
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 1 January 2016
      And the difference at the changed annex I point 2.4.1
      When the reader asks which acts made each cell and row
      Then the cell in row 12, column 11 shows these steps
        | text of      | modification | acts     |
        | 5 March 2014 | replaced     | 136/2014 |
      And row 8 shows these steps
        | text of        | modification | acts     |
        | 1 January 2016 | inserted     | 2016/427 |

    Example: The cells after an inserted cell pair by their words, not by their column
      Given the comparison of the texts of 692/2008 of 4 June 2012 and of 2 August 2012
      And the difference at the changed annex I point 2.4.1
      Then the different cells of row 4 are
        | earlier column | later column | change   |
        | none           | 5            | inserted |

    Example: A cell after an inserted cell pairs with the earlier cell that is like it
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 7 June 2017
      And the changed difference with eId "anx/level_1"
      Then the different cells of row 1 are
        | earlier column | later column | change   |
        | none           | 3            | inserted |
        | 3              | 4            | changed  |

  # The decisions of the viewer

  Rule: cells-and-rows-name-the-acts · The cells and the rows name the acts of a difference
    # @start region="cells-and-rows-name-the-acts"
    An occurrence that the two texts have can change only in the cells and the rows of its tables.
    Then the sidenote has no line for the occurrence. The acts of the difference are the acts of
    its cells and rows, in one step for each text.
    A step that inserted a cell or a row in the occurrence, or deleted one from it, amended the
    occurrence.
    # @end

    Example: Two acts replaced cells of a table, and the words of the point did not change
      Given the comparison of the texts of 2018/2019 of 20 February 2025 and of 23 June 2025
      And the difference at the changed annex point 1
      When the reader asks which acts made each cell and row
      Then the sidenote has no line for the occurrence
      And the acts of the difference are in these steps
        | text of      | modification | acts                    |
        | 23 June 2025 | replaced     | 2025/1088 and 2025/1091 |

    Example: An act inserted rows in a table of a point, and the words of the point did not change
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      And the difference at the changed annex I appendix 6 point 1
      When the reader asks which acts made each cell and row
      Then the sidenote has no line for the occurrence
      And the acts of the difference are in these steps
        | text of      | modification | acts     |
        | 5 March 2014 | amended      | 136/2014 |

    Example: The words of a point and cells of its table changed
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      And the difference at the changed annex I point 2.4.1
      When the reader asks which acts made each cell and row
      Then the sidenote has a line for the occurrence

  Rule: a-line-for-a-cell-of-an-inserted-row · A line for a cell of an inserted row
    # @start region="a-line-for-a-cell-of-an-inserted-row"
    A row that the later text inserted whole has a line. A cell of the row without its own tags has
    no line of its own, also if different acts made the cell and the row. A cell of the row with its
    own tags has a line of its own if different acts made the cell and the row.
    # @end

    Example: The cells of an inserted row name the act of the row
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      And the difference at the changed point 12.4.2.4
      When the reader asks which acts made each cell and row
      Then row 1 shows these steps
        | text of       | modification | acts     |
        | 15 March 2021 | inserted     | 2021/255 |
      And the row has no line for a cell

    Example: A cell without its own tags, and different acts made the cell and its row
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 4 February 2015
      And the difference at the changed annex I appendix 6 point 1
      When the reader asks which acts made each cell and row
      Then row 30 has no line for a cell

    # The text of 16 December 2025 tags row 3a of the annex with 2025/2519, and the cell of the
    # standard with Corrigendum 1 to 2025/2519.
    Example: A cell with its own tags, and different acts made the cell and its row
      Given the comparison of the texts of Decision 2023/740 of 5 April 2023 and of 16 December 2025
      And the changed difference with eId "anx"
      When the reader asks which acts made each cell and row
      Then row 5 shows these steps
        | text of          | modification | acts               |
        | 16 December 2025 | inserted     | Decision 2025/2519 |
      And the cell in row 5, column 2 shows these steps
        | text of          | modification | acts                             |
        | 16 December 2025 | corrected    | Corrigendum 1 to Decision 2025/2519 |

  @principle:no-guess
  Rule: the-acts-before-the-first-text · The acts come before the first text
    # @start region="the-acts-before-the-first-text"
    The sidenote names the first text that has a change only if it names no act for the change. If
    it names the acts of which one made the change, it does not name the first text.
    # @end

    Example: The sidenote names the acts of which one made a change, and not its first text
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 7 June 2017
      When the reader asks which acts made the differences that the data names no act for
      Then one of 2017/815 and 2017/837 made 1 difference, and the data does not identify the act
      When the reader asks what the sidenote says of each of them
      Then the sidenote names the acts of which one made it, and no first text

    Example: The sidenote names the first text of a change if it names no act
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 19 June 2011
      And the difference at the changed annex XIII point 3.4
      When the reader asks which acts made the change
      And the reader asks where the change first appears
      And the reader asks what the sidenote says
      Then the sidenote names the text of 19 June 2011
