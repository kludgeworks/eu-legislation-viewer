# SPDX-License-Identifier: MIT
Feature: Search
  A citation has the year and the number of an act. The year or the number can come first.
  A slash separates the two numbers. A citation can also name the type of act.

  # Reason: the CELEX number gives the year and the number of an act, but not how the Official
  # Journal writes them. The limits come from the English titles of the 171 957 regulations,
  # directives and decisions of the catalogue. All the regulations of 1998 have "No", the number
  # and the year of two digits, and all the regulations of 1999 have the year of four digits.
  # The limit is the year of the number, not the date of the act: Decision 1999/1/EC is of
  # 14 December 1998. From 2015, the acts have one numbering, also the acts of 2015 that are of
  # 2014.
  Rule: the-number-as-written · How the Official Journal writes the number of an act
    # @start region="the-number-as-written"
    The Official Journal writes an act's number with the year and the number. The form changes
    with the type of act and the year of its number.
    - An act of 2015 or later: the year of four digits, then the number.
    - A regulation from 1999 to 2014: "No", the number, then the year of four digits.
    - A regulation until 1998: "No", the number, then the year of two digits.
    - A directive or a decision from 1999 to 2014: the year of four digits, then the number.
    - A directive or a decision until 1998: the year of two digits, then the number.
    - A decision until 2014 can have "Decision No" before its number in the title. This decision
      uses the form for a regulation of the same year.
    # @end

    Example: An act from 2015
      Then the Official Journal writes the numbers of these acts:
        | act        | title                                                                     | number    |
        | 32015R0001 | Commission Delegated Regulation (EU) 2015/1 of 30 September 2014         | 2015/1    |
        | 32015R1998 | Commission Implementing Regulation (EU) 2015/1998 of 5 November 2015     | 2015/1998 |
        | 32016L0680 | Directive (EU) 2016/680 of the European Parliament and of the Council    | 2016/680  |
        | 32019R0103 |                                                                           | 2019/103  |

    Example: A regulation from 1999 to 2014
      Then the Official Journal writes the numbers of these acts:
        | act        | title                                                                     | number       |
        | 31999R0001 | Commission Regulation (EC) No 1/1999 of 5 January 1999                    | No 1/1999    |
        | 32010R0185 | Commission Regulation (EU) No 185/2010 of 4 March 2010                    | No 185/2010  |
        | 32014R1384 | Regulation (EU) No 1384/2014 of the European Parliament and of the Council | No 1384/2014 |

    Example: A regulation until 1998
      Then the Official Journal writes the numbers of these acts:
        | act        | title                                                     | number      |
        | 31998R2531 | Council Regulation (EC) No 2531/98 of 23 November 1998    | No 2531/98  |
        | 31998R2852 | Commission Regulation (EC) No 2852/98 of 30 December 1998 | No 2852/98  |
        | 31998R2015 | Commission Regulation (EC) No 2015/98 of 22 September 1998 | No 2015/98 |

    Example: A directive or a decision from 1999 to 2014
      Then the Official Journal writes the numbers of these acts:
        | act        | title                                                       | number   |
        | 31999L0001 | Commission Directive 1999/1/EC of 21 January 1999           | 1999/1   |
        | 31999D0001 | 1999/1/EC: Commission Decision of 14 December 1998          | 1999/1   |
        | 32010D0185 | 2010/185/CFSP: Political and Security Committee Decision Atalanta/2/2010 | 2010/185 |
        | 32014L0001 | Commission Delegated Directive 2014/1/EU of 18 October 2013 | 2014/1   |
        | 32008L0050 |                                                             | 2008/50  |

    Example: A directive or a decision until 1998
      Then the Official Journal writes the numbers of these acts:
        | act        | title                                                    | number |
        | 31995L0046 | Directive 95/46/EC of the European Parliament and of the Council | 95/46 |
        | 31998L0001 | Commission Directive 98/1/EC of 8 January 1998           | 98/1   |
        | 31998D0001 | 98/1/EC, Euratom: Council Decision of 18 December 1997   | 98/1   |

    Example: A decision with "Decision No" in its title
      Then the Official Journal writes the numbers of these acts:
        | act        | title                                                                       | number       |
        | 32013D1082 | Decision No 1082/2013/EU of the European Parliament and of the Council       | No 1082/2013 |
        | 31996D1692 | Decision No 1692/96/EC of the European Parliament and of the Council         | No 1692/96   |

  Rule: a-citation-goes-to-one-act · The search goes to the first act that the citation names
    # @start region="a-citation-goes-to-one-act"
    A citation names acts with its year and number. The year or the number can come first.
    If the reader types a type or subtype, only acts of that type or subtype qualify.
    The types are Regulation, Directive and Decision. The subtypes are Implementing and Delegated.

    Acts with the number as typed come first. The number as typed agrees with the order and the
    digits of the two numbers in the Official Journal. It also agrees with each of these items
    that the reader types: "No", the designation, for example "(EC)", and the suffix, for
    example "/CFSP". Without "No", an act that the Official Journal writes without "No" comes
    before an act with "No".

    Each group has the order of its CELEX numbers. The search goes to the first act.
    # @end

    Example: The year and the number in the other order
      Given these acts have the year and the number of the citation:
        | act      | type | title                                                                 |
        | 2016/679 | REG  | Regulation (EU) 2016/679 of the European Parliament and of the Council |
      When the reader types "679/2016"
      Then the search goes to 2016/679

    Example: The number as written tells two acts apart
      Given these acts have the year and the number of the citation:
        | act               | type | title                                                                    |
        | 185/2010          | REG  | Commission Regulation (EU) No 185/2010 of 4 March 2010                   |
        | Decision 2010/185 | DEC  | 2010/185/CFSP: Political and Security Committee Decision Atalanta/2/2010 |
      When the reader types "185/2010"
      Then the citation names 185/2010 first, then Decision 2010/185

    Example: The number of a decision as written
      Given these acts have the year and the number of the citation:
        | act               | type | title                                                                    |
        | 185/2010          | REG  | Commission Regulation (EU) No 185/2010 of 4 March 2010                   |
        | Decision 2010/185 | DEC  | 2010/185/CFSP: Political and Security Committee Decision Atalanta/2/2010 |
      When the reader types "2010/185"
      Then the citation names Decision 2010/185 first, then 185/2010

    Example: The type of act tells the two acts apart
      Given these acts have the year and the number of the citation:
        | act               | type | title                                                                    |
        | 185/2010          | REG  | Commission Regulation (EU) No 185/2010 of 4 March 2010                   |
        | Decision 2010/185 | DEC  | 2010/185/CFSP: Political and Security Committee Decision Atalanta/2/2010 |
      When the reader types "Decision 2010/185/EU"
      Then the search goes to Decision 2010/185

    Example: Two acts have the number as written
      Given these acts have the year and the number of the citation:
        | act        | type    | title                                                      |
        | 32015R0098 | REG_DEL | Commission Delegated Regulation (EU) 2015/98 of 18 November 2014 |
        | 31998R2015 | REG     | Commission Regulation (EC) No 2015/98 of 22 September 1998 |
      When the reader types "2015/98"
      Then the citation names 32015R0098 first, then 31998R2015

    Example: "No" tells the two acts apart
      Given these acts have the year and the number of the citation:
        | act        | type    | title                                                      |
        | 31998R2015 | REG     | Commission Regulation (EC) No 2015/98 of 22 September 1998 |
        | 32015R0098 | REG_DEL | Commission Delegated Regulation (EU) 2015/98 of 18 November 2014 |
      When the reader types "Regulation (EC) No 2015/98"
      Then the citation names 31998R2015 first, then 32015R0098

    Example: "No" without a type tells the two acts apart
      Given these acts have the year and the number of the citation:
        | act        | type    | title                                                      |
        | 31998R2015 | REG     | Commission Regulation (EC) No 2015/98 of 22 September 1998 |
        | 32015R0098 | REG_DEL | Commission Delegated Regulation (EU) 2015/98 of 18 November 2014 |
      When the reader types "No 2015/98"
      Then the citation names 31998R2015 first, then 32015R0098

    Example: The designation tells the two acts apart
      Given these acts have the year and the number of the citation:
        | act        | type    | title                                                      |
        | 31998R2015 | REG     | Commission Regulation (EC) No 2015/98 of 22 September 1998 |
        | 32015R0098 | REG_DEL | Commission Delegated Regulation (EU) 2015/98 of 18 November 2014 |
      When the reader types "Regulation (EU) 2015/98"
      Then the citation names 32015R0098 first, then 31998R2015

    Example: The number of an act from 2015 as written
      Given these acts have the year and the number of the citation:
        | act        | type     | title                                                                 |
        | 31998R2015 | REG      | Commission Regulation (EC) No 2015/98 of 22 September 1998            |
        | 32015R1998 | REG_IMPL | Commission Implementing Regulation (EU) 2015/1998 of 5 November 2015 |
      When the reader types "2015/1998"
      Then the citation names 2015/1998 first, then 31998R2015

    Example: A year of two digits as written
      Given these acts have the year and the number of the citation:
        | act        | type | title                                                  |
        | 31998R2531 | REG  | Council Regulation (EC) No 2531/98 of 23 November 1998 |
      When the reader types "Regulation (EC) No 2531/98"
      Then the search goes to 31998R2531

    Example: No act has the number as written
      Given these acts have the year and the number of the citation:
        | act        | type | title                                                  |
        | 31998R2531 | REG  | Council Regulation (EC) No 2531/98 of 23 November 1998 |
      When the reader types "2531/1998"
      Then the search goes to 31998R2531

    Example: A decision and a directive have the number as written
      Given these acts have the year and the number of the citation:
        | act        | type          | title                                                            |
        | 31995D0046 | DEC_ENTSCHEID | 95/46/EC: Commission Decision of 22 February 1995                |
        | 31995L0046 | DIR           | Directive 95/46/EC of the European Parliament and of the Council |
        | 31995R0046 | REG           | COMMISSION REGULATION (EC) No 46/95 of 12 January 1995           |
      When the reader types "95/46/EC"
      Then the citation names 31995D0046 first, then 31995L0046 and 31995R0046

    Example: The type of act tells the directive apart
      Given these acts have the year and the number of the citation:
        | act        | type          | title                                                            |
        | 31995D0046 | DEC_ENTSCHEID | 95/46/EC: Commission Decision of 22 February 1995                |
        | 31995L0046 | DIR           | Directive 95/46/EC of the European Parliament and of the Council |
        | 31995R0046 | REG           | COMMISSION REGULATION (EC) No 46/95 of 12 January 1995           |
      When the reader types "Directive 95/46/EC"
      Then the search goes to 31995L0046

    Example: An implementing regulation
      Given these acts have the year and the number of the citation:
        | act       | type     | title                                                                |
        | 2015/1998 | REG_IMPL | Commission Implementing Regulation (EU) 2015/1998 of 5 November 2015 |
      When the reader types "Implementing Regulation (EU) 2015/1998"
      Then the search goes to 2015/1998

    Example: A delegated regulation
      Given these acts have the year and the number of the citation:
        | act      | type    | title                                                            |
        | 2019/945 | REG_DEL | Commission Delegated Regulation (EU) 2019/945 of 12 March 2019   |
      When the reader types "Delegated Regulation (EU) 2019/945"
      Then the search goes to 2019/945

    Example: A subtype that the act does not have
      Given these acts have the year and the number of the citation:
        | act      | type | title                                                                 |
        | 2016/679 | REG  | Regulation (EU) 2016/679 of the European Parliament and of the Council |
      When the reader types "Implementing Regulation 2016/679"
      Then the citation names no act

  Rule: a-year-of-two-digits · A year of two digits is before 2000
    # @start region="a-year-of-two-digits"
    A number in a citation can be the year of the act:
    - A number of four digits is the year.
    - A number of two digits is a year from 1900 to 1999.
    - A number of one digit or of three digits is no year.
    # @end

    Example: A regulation from 1998
      When the reader types "2531/98"
      Then the number "98" can be the year 1998
      And the number "2531" can be the year 2531

    Example: A regulation from 2010
      When the reader types "185/2010"
      Then the number "2010" can be the year 2010
      But the number "185" can be no year

    Example: A directive from 1995
      When the reader types "Directive 95/46/EC"
      Then the number "95" can be the year 1995
      And the number "46" can be the year 1946

    Example: A number of one digit
      When the reader types "2015/1"
      Then the number "1" can be no year

  # The decisions of the viewer

  # Reason: from 2015, EU acts share one numbering, so the number alone names one act. Before 2015,
  # a regulation and a directive can have the same number, so the citation adds the kind of act.
  Rule: a-page-cites-an-act-by-its-number · A page cites an act by its number
    # @start region="a-page-cites-an-act-by-its-number"
    A page cites an act in the first of these forms that applies:
    - A corrigendum: "Corrigendum", its number, "to", and the citation of the act that it corrects.
    - A regulation before 2015, if its English title gives "Regulation", the words in brackets,
      "No" and its number: "Reg.", the words in brackets, and its number.
    - A directive or a decision before 2015, if its English title gives "Directive" or "Decision",
      its number and the letters after the number: "Dir." or "Dec.", its number, and those letters.
    - All other acts: the number, else the CELEX number.

    The number of an act is its number as the Official Journal writes it, without "No".
    # @end

    Example: A corrigendum
      Then a page cites these acts:
        | act             | title                                                                                   | citation                  |
        | 32008R0767R(05) | Corrigendum to Regulation (EC) No 767/2008 of the European Parliament and of the Council | Corrigendum 5 to 767/2008 |

    Example: Regulations before 2015
      Then a page cites these acts:
        | act        | title                                                                                     | citation           |
        | 32009R0810 | Regulation (EC) No 810/2009 of the European Parliament and of the Council of 13 July 2009 | Reg. (EC) 810/2009 |
        | 32012R0173 | Commission Implementing Regulation (EU) No 173/2012 of 29 February 2012                   | Reg. (EU) 173/2012 |

    Example: A directive and a decision before 2015
      Then a page cites these acts:
        | act        | title                                                                                   | citation          |
        | 32002L0073 | Directive 2002/73/EC of the European Parliament and of the Council of 23 September 2002 | Dir. 2002/73/EC   |
        | 32007D0533 | Council Decision 2007/533/JHA of 12 June 2007                                           | Dec. 2007/533/JHA |

    Example: Other acts
      Then a page cites these acts:
        | act         | title                                                                                                       | citation    |
        | 32015R1998  | Commission Implementing Regulation (EU) 2015/1998 of 5 November 2015                                        | 2015/1998   |
        | 32012D0827  | 2012/827/EU: Council Decision of 18 December 2012                                                           | 2012/827    |
        | 22026A00184 | Interim Agreement on Trade between the European Union, of the one part, and the Common Market of the South | 22026A00184 |

    Example: A framework decision without a title
      Then a page cites these acts:
        | act        | citation |
        | 32002F0584 | 2002/584 |
