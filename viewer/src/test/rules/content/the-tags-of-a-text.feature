# SPDX-License-Identifier: MIT
Feature: The tags of a text
  A tag of a consolidated text names an amending act and what it did to a part of the text:
  replaced, inserted, deleted or renumbered. The content module reads the tags of each text.

  @principle:where-a-change-shows
  Rule: tags-of-an-occurrence · The tags of an occurrence
    # @start region="tags-of-an-occurrence"
    An occurrence's tags are its own, each one time and in order. An occurrence without tags gets
    the tags of an occurrence that holds it in the structure of the text. This is the nearest such
    occurrence that an act put in its form whole. That act replaced or inserted the occurrence with
    all that is in it.

    The same applies to the tags of an occurrence if the tags in its tables do not count.

    The own tags of an occurrence are the tags on it and on its parts that have no number. These
    parts are its words, its paragraphs without a number, its tables, and the words that an act
    deleted in it. A deleted provision that the text keeps is not a part of the occurrence that
    holds it. The tag of the kept deletion names the act that deleted it.
    # @end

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

    Example: A tag on the table of a point and on its words is there one time
      Given the consolidated version of 692/2008 of 1 January 2016
      When the reader asks for the tags of annex I appendix 6 point 1
      Then the tags are
        | act      | modification | taken from |
        | 459/2012 | replaced     |            |
        | 136/2014 | replaced     |            |

    Example: Words that an act deleted in a point are a tag of the point
      Given the consolidated version of Directive 2013/36 of 11 January 2026
      When the reader asks for the tags of article 18 point (e)
      Then the tags are
        | act                 | modification | taken from |
        | Directive 2024/1619 | deleted      |            |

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

    Example: The tag of a deleted point that the text keeps names the act that deleted it
      Given the consolidated version of 2015/1998 of 22 March 2026
      When the reader asks for the tags of the deleted point 6.1.3
      Then the tags are
        | act      | modification | taken from |
        | 2019/103 | deleted      |            |

    Example: A point without tags gets the tag of the point that an act replaced whole
      Given the consolidated version of 2015/1998 of 22 March 2026
      When the reader asks for the tags of point 1.2.2.3 point (a)
      Then the tags are
        | act      | modification | taken from    |
        | 2026/449 | replaced     | point 1.2.2.3 |

    Example: A point without tags gets the tag of the point that an act inserted whole
      Given the consolidated version of 2015/1998 of 22 March 2026
      When the reader asks for the tags of point 6.0.6 point (a)
      Then the tags are
        | act       | modification | taken from  |
        | 2024/1255 | inserted     | point 6.0.6 |

    Example: An indent with tags only in its table gets the tag from around it if they do not count
      Given the consolidated version of 692/2008 of 4 February 2015
      And the tags in the tables do not count
      When the reader asks for the tags of annex III point 3.8 indent 5
      Then the tags are
        | act      | modification | taken from          |
        | 630/2012 | replaced     | annex III point 3.8 |

    Example: An article does not get the tag of a different section with the same number
      Given the consolidated version of Directive 2013/36 of 11 January 2026
      When the reader asks for the tags of article 112
      Then there are no tags
