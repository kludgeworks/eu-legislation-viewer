# SPDX-License-Identifier: MIT
Feature: Who made a change, and from when
  What the sidenote of a difference says: which act made the change, in which order, and from
  when it applies.

  Rule: only-acts-between-the-texts · An act that the earlier text includes
    The sidenote reads these sources:
    - the tags of the occurrence in the later text
    - Cellar's amendments of the occurrence

    A source can name an act that the earlier text includes. The sidenote does not name that act
    if no date of the act is after the earlier day.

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

  @revision-5
  Rule: tags-of-an-occurrence · The tags of an occurrence
    An occurrence's tags are its own, each one time and in order. An occurrence without tags gets
    the tags on the nearest occurrence around it that an act put in its form whole. That act
    replaced or inserted the occurrence with all that is in it.

    The own tags of an occurrence are the tags on it and on its parts that have no number. These
    parts are its words, its paragraphs without a number, its tables, and the words that an act
    deleted in it.
    A deleted provision that the text keeps is not a part of the occurrence around it. Its tag
    tells only which act deleted that provision (who-deleted-an-occurrence).

    The viewer finds the tags thus for each occurrence that it reads the tags of:
    - the occurrence of a difference
    - a neighbour of a difference, which the Synopsis shows

    Example: A point has a tag of its own
      Given the consolidated version of 2015/1998 of 1 October 2026
      When the reader asks for the tags of point 8.1.2.3 point (c)
      Then the tags are
        | act      | modification | taken from |
        | 2026/449 | replaced     |            |

    Example: A point has more than one tag, each one time and in the order in which they are
      Given the consolidated version of 2015/1998 of 1 October 2026
      When the reader asks for the tags of point 6.8.3.1
      Then the tags are
        | act       | modification | taken from |
        | 2017/815  | replaced     |            |
        | 2022/1174 | deleted      |            |

    Example: A deleted point that the text keeps is not a part of the point around it
      Given the consolidated version of 2015/1998 of 22 March 2026
      When the reader asks for the tags of point 6.3.2.6 point (e)
      Then the tags are
        | act      | modification | taken from |
        | 2017/815 | replaced     |            |
      But the tags do not name 2022/1174

    Example: Deleted points that the text keeps do not tag the paragraph around them
      Given the consolidated version of Directive 2013/36 of 11 January 2026
      When the reader asks for the tags of article 67 paragraph 1
      Then there are no tags

    Example: A point without tags gets the tag of the point that an act replaced whole
      Given the consolidated version of 2015/1998 of 22 March 2026
      When the reader asks for the tags of point 1.2.2.3 point (a)
      Then the tags are
        | act      | modification | taken from    |
        | 2026/449 | replaced     | point 1.2.2.3 |

    Example: A neighbour without tags gets the tag of the point that an act replaced whole
      Given the consolidated version of 2015/1998 of 22 March 2026
      When the reader asks for the tags of the neighbour point 1.2.2.3 point (a)
      Then the tags are
        | act      | modification | taken from    |
        | 2026/449 | replaced     | point 1.2.2.3 |

  @revision-2
  Rule: tags-of-a-cell-and-a-row · The tags of a cell and of a row of a table
    A cell or a row of a table that is different has tags. The own tags of a cell are the tags in
    the cell. The own tags of a row are the tags on the row.

    A cell or a row without tags gets those of the nearest part around it that has some. These parts
    are its row, its table, and then the occurrence that holds the table. The tags of that
    occurrence are those of its words that are not in its tables.

    Example: A cell has a tag of its own
      Given the comparison of the texts of 2018/2019 of 20 February 2025 and of 23 June 2025
      And the difference at the changed annex point 1
      When the reader asks which acts made each cell and row
      Then the cell in row 5, column 2 shows these steps
        | text of      | modification | acts      |
        | 23 June 2025 | replaced     | 2025/1088 |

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
  @revision-2
  Rule: who-deleted-an-occurrence · Who deleted an occurrence
    The later text does not have a deleted occurrence, so the occurrence has no tags of its own that
    tell which act deleted it. Other tags can tell it:
    - A consolidated text frequently keeps a deleted provision, with the mark of a deletion and the
      tag of the act that deleted it. That act deleted it.
    - If the text does not keep the occurrence, an act that replaced the whole occurrence around it
      deleted it with the other content.

    If none of the two applies, no tag names the act.

    The same applies to a deleted row or cell of a table. The tags of its table and of its
    occurrence in the later text tell which act deleted it.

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

    Example: Nothing in the later text names the act
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      And the difference at the deleted article 23 paragraph 1 point (a)
      Then the difference has no tags

    Example: An act replaced the point around a deleted table whole
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      And the difference at the changed annex XII point 3.3
      When the reader asks which acts made each cell and row
      Then the deleted row 1 of table 1 shows these steps
        | text of      | modification | acts     |
        | 5 March 2014 | deleted      | 136/2014 |

  @revision-2
  Rule: tags-else-cellar · The tags, else Cellar, name the acts
    For each text, the tags tell which acts the sidenote names. Cellar names the acts of a text only
    if no tag names an act of that text.

    A cell or a row of a table gets no act from Cellar as the act that made its change. Cellar
    records an amendment for an occurrence, not for a cell. A tag can name no act for a cell or a
    row. Then Cellar's acts for the occurrence are only the acts of which one made the change
    (no-act-named).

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

    Example: Cellar names two acts
      Given the comparison of the texts of 2015/1998 of 31 December 2021 and of 1 January 2026
      And the difference at the deleted point 6.5.4
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of     | modification | acts      |
        | 1 July 2022 | replaced     | 2022/1174 |
        | 26 May 2024 | deleted      | 2024/1255 |

    Example: Cellar names an act for an occurrence, and no tag names an act for a row of its table
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 19 June 2011
      And the difference at the changed annex I appendix 4 part 2
      When the reader asks which acts made each cell and row
      Then the line of the occurrence shows these steps
        | text of      | modification | acts     |
        | 19 June 2011 | amended      | 566/2011 |
      And the line of row 1 names no act
      And the acts of which one made the change of row 1 are 566/2011

  @revision-2
  Rule: acts-changed-together · Acts that changed an occurrence together
    Acts with tags that say that they replaced the same occurrence changed it together. They are one
    step, in the first text that includes all of them.

    The same applies to a cell of a table. Acts that tag different cells in one text each changed
    their own cell.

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

  Rule: no-act-named · If no data names the act
    This rule applies if no tag and no amendment in Cellar names an act for a difference. The
    sidenote does not guess the act.

    The sidenote names the acts of which one made the change if the two conditions are correct:
    - Two or more acts that are not corrigenda are between the two texts of the comparison.
    - One text is the first text that includes each of these acts.

    It tells the reader that the data does not identify the act. If the conditions are not correct,
    the sidenote names no act.

    Example: One text is the first text that includes two acts, and no data identifies the act
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 15 March 2021
      When the reader asks which acts made the differences that the data names no act for
      Then one of 2019/413 and 2021/255 made 3 differences, and the data does not identify the act

    Example: Two texts between the two texts of the comparison first include acts
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 31 December 2021
      When the reader asks which acts made the differences that the data names no act for
      Then the sidenote names no act for each of them

  @revision-3
  Rule: first-text-with-the-change · The first text that has a change of no named act
    The sidenote can name no act for a difference (no-act-named). It then names the first text
    that has the change, and the acts that this text consolidates. To find this text:
    1. Start at the text of the earlier day.
    2. Compare each text with the next text. Stop at the text of the later day.
    3. Skip a pair if the viewer did not make its two texts.
    4. Stop at the first pair that has the difference in its comparison. Its later text is the first
       text that has the change.

    Example: The later text follows the earlier text
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      And the difference at the deleted point 12.9.3.14
      When the reader asks which acts made the change
      Then the sidenote names no act
      When the reader asks where the change first appears
      Then it first appears in the text of 22 March 2026, which consolidates 2026/449 and Corrigendum 1 to 2026/449

    Example: The first pair of neighbouring texts that has the difference in its comparison
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 1 October 2026
      And the difference at the deleted point 12.9.3.14
      When the reader asks which acts made the change
      Then the sidenote names no act
      When the reader asks where the change first appears
      Then it first appears in the text of 22 March 2026, which consolidates 2026/449 and Corrigendum 1 to 2026/449

    Example: The sidenote ignores a pair if the viewer did not make its two texts
      Given the comparison of the texts of 2015/1998 of 31 December 2021 and of 22 March 2026
      And the viewer made only the texts of 31 December 2021, 1 January 2026 and 22 March 2026
      And the difference at the deleted point 12.9.3.14
      When the reader asks which acts made the change
      Then the sidenote names no act
      When the reader asks where the change first appears
      Then it first appears in the text of 22 March 2026, which consolidates 2026/449 and Corrigendum 1 to 2026/449

  @revision-3
  Rule: amendments-around-and-in-an-occurrence · Amendments of the occurrences around an occurrence and in it
    The amendments of an occurrence in Cellar include those of an occurrence around it. If the
    comparison shows the whole occurrence as inserted or deleted, they also include those of the
    occurrences in it. A changed occurrence does not get those of the occurrences in it, because
    those occurrences are differences of their own.

    A point can have a number that puts it in a different point, while the text keeps it next to
    that point. That point counts as in the other point.

    A text can keep a deleted provision and have a live provision with the same number. If the
    act of an amendment at that number deleted the kept provision, the amendment is an amendment
    of the deleted provision. It is not an amendment of the live provision.

    Example: A point gets the amendment of the point around it
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 16 February 2020
      And the difference at the inserted point 11.2.3.8 point (h)
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of     | modification | acts     |
        | 7 June 2017 | inserted     | 2017/815 |

    Example: A point that the text keeps next to its point gets that point's amendment
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 31 December 2021
      And the difference at the changed point 3.0.6
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of       | modification | acts     |
        | 7 June 2017   | replaced     | 2017/815 |
        | 15 March 2021 | replaced     | 2019/413 |

    Example: An inserted point gets the amendments of the points in it
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 1 January 2026
      And the difference at the inserted point 6.8.7
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of       | modification | acts     |
        | 15 March 2021 | inserted     | 2021/255 |
        | 1 April 2023  | amended      | 2023/566 |

    Example: A live point does not get the deletion of a kept point with the same number
      Given the comparison of the texts of 2015/1998 of 15 March 2021 and of 1 January 2026
      And the difference at the inserted point 6.1.3
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of     | modification | acts      |
        | 1 July 2022 | inserted     | 2022/1174 |

    Example: A changed point does not get the amendments of the points in it
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 16 February 2020
      And the difference at the changed point 12.0
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of          | modification | acts     |
        | 16 February 2020 | replaced     | 2020/111 |
      But the sidenote does not name 2019/103

    @known-bug @ISS-326
    Example: A record for the text of a chapter is not an amendment of a point in the chapter
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 31 December 2021
      And the difference at the changed point 4.0.3
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of         | modification | acts     |
        | 1 February 2019 | replaced     | 2019/103 |

  Rule: the-line-of-an-occurrence · The acts on the line of an occurrence
    The line of an occurrence names only the acts that changed its own words. An act that changed
    only a cell or a row of its tables is on the line of that cell or row. An act that changed the
    words and a cell or a row is on each of the two lines. The act that deleted a provision that the
    text keeps is not on the line of the occurrence around it.

    Example: The line of a point does not name the act that deleted a point in it
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 1 January 2026
      And the difference at the changed point 6.3.2.6 point (e)
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of       | modification | acts                  |
        | 7 June 2017   | replaced     | 2017/815              |
        | 15 March 2021 | replaced     | 2019/413 and 2021/255 |
      But the sidenote does not name 2022/1174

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

  Rule: corrigendum-corrects · A corrigendum corrects
    A difference that only corrigenda made is a correction, not an amendment. A difference that an
    amending act made, alone or together with a corrigendum, is not a correction. A difference that
    no known act made is also not a correction.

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

  @revision-2
  Rule: one-step-for-each-text · One step for each text
    The acts are in steps, one step for each text that first includes them, oldest first.
    The same applies to a cell and a row of a table.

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

  Rule: tagged-act-was-last · The act that the tags name was last
    The act that the tags name was the last act to change the occurrence. So it comes after the acts
    that only Cellar names, also if an earlier text includes it.

    Example: The tagged act comes after an act that only Cellar names
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 31 December 2021
      And the difference at the changed point 4.0.3
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of          | modification | acts     |
        | 15 March 2021    | replaced     | 2019/413 |
        | 31 December 2021 | replaced     | 2019/103 |

  @revision-2
  Rule: modification-of-each-step · The modification of each step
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

  @revision-3
  Rule: modification-without-an-act · The modification if the data names no act
    If the data names no act for a difference, the modification tells what happened to the
    occurrence:
    - The later text inserted the occurrence: the modification is "inserted".
    - The later text deleted the occurrence: the modification is "deleted".
    - The two texts have the occurrence, with different words: the modification is "amended".

    The sidenote that names the first version with the change uses the same word.

    The same applies to a cell and a row of a table, also in an occurrence that the two texts have.
    An inserted row or cell is "inserted". A changed cell is "amended".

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
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      And the difference at the deleted point 12.9.3.14
      When the reader asks where the change first appears
      Then the sidenote gives the word deleted for the change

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

  Rule: act-named-for-a-part · An act that an earlier text includes, named for a later part
    An earlier text can include an act. The act can change the text again when a later part of the
    act starts to apply. The sidenote names the act for the change if the two conditions are
    correct:
    - The occurrence has the tag of the act.
    - One of the dates of the act is after the earlier day and not after the later day.

    The change applies from that date.

    Example: A directive that applies in part from the day of the later text
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      And the difference at the inserted article 3 paragraph 1 point (9a)
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of         | modification | acts               |
        | 11 January 2026 | inserted     | Directive 2024/1619 |
      And the sidenote names Directive 2024/1619 for its part that applies from 11 January 2026

  @revision-2
  Rule: modification-from-cellar · The modification that Cellar gives
    If the text has no tag for an act, Cellar gives the act's amendment of the occurrence a role.
    The role tells what the act did:
    - a replacement replaced the occurrence
    - an addition inserted it
    - a deletion or a repeal deleted it
    - an amendment amended it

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
  Rule: act-changes-only-what-the-law-has · An act changes only what the law has
    An act can change an occurrence only while the law has the occurrence: until the act that
    deleted it, as Cellar records it. An act that changes the occurrence around a deleted occurrence
    after the deletion did not change the deleted occurrence.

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

  Rule: live-provision-starts-at-its-insertion · A live provision starts at its insertion
    An act changes a live provision only from the act that inserted it. This also applies if a
    deleted provision that the later text keeps has the same number. An act that a text includes
    before the first text with the inserting act did not change the live provision.

    Example: A live point gets no amendment from before its insertion
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 1 January 2026
      And the difference at the inserted point 6.1.3
      When the reader asks which acts made the change
      Then the sidenote shows these steps
        | text of     | modification | acts      |
        | 1 July 2022 | inserted     | 2022/1174 |
      And the later text keeps point 6.1.3, deleted by 2019/103

  @revision-2
  Rule: the-same-cell-in-each-text · The same cell in each text
    A difference between two texts with a text between them can show a cell that changed in more
    than one step. To find the steps of a cell, the viewer finds the same cell in each pair of texts
    with no text between them:
    - A row keeps its place. The rows that a step inserted or deleted before it do not count.
    - A cell keeps its column while its row has the same number of cells.
    - A cell that a step inserted in its row has no steps before that step.

    Example: A cell keeps its place when a later text inserts rows above it
      Given the comparison of the texts of 692/2008 of 1 July 2013 and of 1 January 2016
      And the difference at the changed annex I point 2.4.1
      When the reader asks which acts made each cell and row
      Then the cell in row 12, column 11 shows these steps
        | text of      | modification | acts     |
        | 5 March 2014 | replaced     | 136/2014 |
      And row 8 shows these steps
        | text of        | modification | acts     |
        | 1 January 2016 | inserted     | 2016/427 |
