# SPDX-License-Identifier: MIT
Feature: What counts as a difference, and how its edits show
  A comparison counts as a difference only a change of the words of the law. It shows the words
  that an act inserted and the words that it deleted: the edits.

  @principle:where-a-change-shows
  Rule: one-difference-for-each-occurrence · One difference for each occurrence
    # @start region="one-difference-for-each-occurrence"
    A difference is an occurrence that the comparison shows as inserted or deleted, or one with
    changes in its own words. Its own words are these:
    - its number
    - its heading
    - its blocks that are not in an occurrence of their own
    - the footnotes that it refers to

    An occurrence in a changed occurrence can be a difference of its own.
    An inserted or deleted occurrence is one difference with all the occurrences in it.

    A move alone is no difference. This includes an opening that moves into a new first paragraph.
    If the words or number change, the moved occurrence is a change at its place in the later text.

    A new occurrence is no difference only if it adds no words of its own and each occurrence in
    it pairs.
    The heading or number of the level around it can appear again.
    # @end

    Example: Old points and their introduction move into the first paragraph
      Given the comparison of the texts of 767/2008 of 11 June 2019 and of 3 August 2021
      Then the occurrences "art_9", "art_9/pnt_1" and "art_9/unp_1" are not differences
      And the occurrences "art_9/unp_1/pnt_1", "art_9/pnt_4" and "art_9/unp_1/pnt_4" are not differences

    Example: Old points move into the first subparagraph
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      Then the occurrences "art_23/par_1", "art_23/par_1/sub_1" and "art_23/par_1/pnt_b" are not differences
      And the occurrences "art_23/par_1/sub_1/pnt_b", "art_23/par_1/pnt_c" and "art_23/par_1/sub_1/pnt_c" are not differences

    Example: A lone paragraph becomes the first subparagraph
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      Then the occurrences "art_23/par_2" and "art_23/par_2/sub_1" are not differences
      When the reader reads the inserted difference with eId "art_23/par_2/sub_2"
      Then it inserts all its words

    Example: A new level repeats its heading but holds a new point
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      And the inserted difference with eId "anx/pnt_12.9.3/level_5/level_1"
      When the reader reads the inserted difference with eId "anx/pnt_12.9.3/level_5/level_1"
      Then it shows the occurrences in it whole, and none of them is a difference of its own
      When the reader asks which acts made the change
      Then the difference is a change of 2026/449

    Example: A renumbered point keeps its words
      Given the texts of the Council Resolution on a Model Agreement for a Joint Investigation Team of 28 January 2022 and of 29 April 2026
      When the reader reads the difference at the changed point 13
      Then it deletes
        """
        12
        """
      And it inserts "13" immediately after it

    Example: A point is not different where only a point in it changed
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      When the reader reads the difference at the changed point 12.6.2
      Then point 12.6 is not different

    Example: An inserted point is one difference, with the points in it
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 31 December 2021
      When the reader reads the difference at the inserted point 6.8.7
      Then it shows the occurrences in it whole, and none of them is a difference of its own

  @principle:where-a-change-shows
  Rule: same-acts-one-difference · The changes of the same acts are one difference
    # @start region="same-acts-one-difference"
    A changed occurrence and the changed or deleted occurrences in it are one difference, shown
    whole, if the same acts made all of them. If not, the occurrence shows only its own content,
    and the occurrences in it that are different are differences of their own.
    # @end

    Example: The same act changed a point and its points
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 31 December 2021
      When the reader reads the difference at the changed point 11.1.3
      Then it shows the occurrences in it whole, and none of them is a difference of its own

    Example: Other acts changed the occurrences in an appendix
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 16 February 2020
      When the reader reads the difference at the changed appendix 5-A
      Then it shows only its own content, and the occurrences in it that are different are differences of their own

  # Reason: the Publications Office sets the full stop after a number.
  Rule: full-stop-after-a-number-is-no-change · A full stop after a number is no change
    # @start region="full-stop-after-a-number-is-no-change"
    "11.3" and "11.3." are the same number. If the only change of an occurrence is the full stop
    after its number, the occurrence is not different.
    # @end

    Example: A point that has no full stop after its number in the later text
      Given the comparison of the texts of 2015/1998 of 2 July 2020 and of 31 December 2021
      Then point 11.3 is not different

  Rule: spaces-are-no-change · Spaces are no change
    # @start region="spaces-are-no-change"
    A run of spaces, non-breaking spaces too, counts as one space. An occurrence that has only a
    change of its spaces is not different. In a changed occurrence, a change of spaces only is not
    an edit.
    # @end

    Example: A point that has only a change of its spaces
      Given the texts of Decision 2022/2319 of 16 December 2024 and of 26 March 2025
      Then annex I point 1 says "DOB: 30 March 1977" in the earlier text and "DOB:30 March 1977" in the later text
      And annex I point 1 is not different

    Example: A space that only the later text has is not an edit
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 19 June 2011
      When the reader reads the difference at the changed annex XII point 2.3
      Then it does not edit "hydrogen-carbon-oxygen ratio: fixed values"

  Rule: form-of-apostrophes-and-quotes · The form of apostrophes, quotation marks and form blanks is no change
    # @start region="form-of-apostrophes-and-quotes"
    The Publications Office chooses the form of an apostrophe or a quotation mark when it sets a
    text. No act changes it. So "institution's" and "institution’s" are the same, and an occurrence
    that has only a change of this form is not different. In a changed occurrence, a word that has
    only a change of its apostrophe has no edit. A quotation mark alone keeps its form, so an
    opening mark pairs only with an opening mark.

    Each of ' ‘ ’ ‚ ‛ ʼ ‹ › is a form of the same mark. Each of " “ ” „ ‟ « » is a form of the
    same mark.

    A form blank is the same type of thing: an ellipsis that is alone as a word, where a form has
    space for an answer. "Make (trade name of manufacturer): …" and "Make (trade name of
    manufacturer):" are the same.
    # @end

    Example: A point that has only a change of the form of its quotation marks
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      Then article 3 paragraph 1 point (60) is not different

    Example: A word that has only a change of its apostrophe has no edit
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 15 March 2021
      When the reader reads the difference at the changed point 6.4.1.2 point (c)
      Then it does not edit "applicant’s"

    Example: A quotation mark pairs only with a quotation mark of its own form
      Given the comparison of the texts of 2015/1998 of 31 December 2021 and of 1 January 2026
      When the reader reads the difference at the changed point 11.0.2
      Then it inserts "’ and ‘recertification"

    Example: A form blank that only the earlier text prints
      Given the texts of 692/2008 of 4 February 2015 and of 1 January 2016
      Then annex I point 2.8 is not different

    Example: A form blank after a colon that only the earlier text prints
      Given the texts of 692/2008 of 4 February 2015 and of 1 January 2016
      Then annex I appendix 3 point 0.1 is not different

    Example: A form blank in a field that only the earlier text prints
      Given the texts of 692/2008 of 4 February 2015 and of 1 January 2016
      Then annex I appendix 3 point 2.17.1 is not different

    Example: A form blank at the end of a table cell
      Given the texts of 692/2008 of 4 February 2015 and of 1 January 2016
      Then annex I point 1.13.3 is not different

  # Reason: the words that a consolidated text keeps with the mark of a deletion are not words of
  # the law.
  Rule: kept-deletion-is-not-words · A kept deletion is not words of the law
    # @start region="kept-deletion-is-not-words"
    The comparison shows a word that an act deleted as deleted, also if the consolidated text keeps
    the word with the mark of a deletion.
    # @end

    Example: A word deleted, which the later text keeps as a kept deletion
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      When the reader reads the difference at the changed article 18 point (e)
      Then it deletes "or"

  @principle:how-parts-pair
  Rule: footnotes-belong-to-their-occurrence · Footnotes belong to their occurrence
    # @start region="footnotes-belong-to-their-occurrence"
    The comparison compares a footnote with the occurrence that refers to it, through the reference
    and not by its number. So an occurrence is not different if its footnote has a different number
    and the same words. A footnote that is different shows below its occurrence, with its edits.
    # @end

    Example: An occurrence that refers to an inserted footnote
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 15 March 2021
      When the reader reads the difference at the changed point 6.3.1.5
      Then it shows the footnotes that it refers to, below it, with their edits

    Example: A footnote that has a different number
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 15 March 2021
      Then point 6.8.1.1 point (b) is not different, though its footnote has a different number
      And its footnote is footnote 5 in the earlier text and footnote 7 in the later text

    Example: A footnote that only the later text has, and the reference to it
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 15 March 2021
      When the reader reads the difference at the changed point 6.3.1.5
      Then it shows footnote 6 below it, inserted whole
      And it marks the reference to footnote 6 inserted

    Example: The footnote of an inserted point
      Given the comparison of the texts of 2015/1998 of 16 February 2020 and of 15 March 2021
      When the reader reads the difference at the inserted point 6.0.4
      Then it shows footnote 4 below it, inserted whole

    Example: A footnote that only the earlier text has
      Given the texts of Decision 2022/2319 of 16 December 2024 and of 26 March 2025
      When the reader reads the difference at the changed article 1 paragraph 1
      Then it shows footnote 1 below it, deleted whole

    Example: An occurrence with a change only in the words of its footnote
      Given the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      When the reader reads the difference at the changed annex I appendix 3 point 3.2.1.8
      Then it shows footnote 20 below it with its edits, not inserted or deleted whole
      And it does not mark the reference to footnote 20

    Example: A footnote at the end of the annex of the act as adopted
      Given the texts of 2015/1998 as adopted and of 29 February 2016
      Then point 1.0.5 is not different, though its footnote has a different number
      And its footnote is footnote 2 in the earlier text and footnote 5 in the later text

    Example: The indents of a footnote with a changed number
      Given the texts of 692/2008 of 19 March 2013 and of 1 July 2013
      Then no indent of a footnote is a difference of its own

  Rule: preamble-of-one-text · The comparison does not compare a preamble that only one text has
    # @start region="preamble-of-one-text"
    The Publications Office publishes some consolidated texts without the preamble, though no act
    deleted it. So if only one text has a preamble, the comparison does not compare its citations
    and recitals. A preamble without citations and recitals is no preamble.
    # @end

    Example: A consolidated text without the preamble
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 16 February 2020
      Then the later text has no preamble

    Example: No citation of a preamble that only the earlier text has is different
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 16 February 2020
      Then no citation is different

    Example: No recital of a preamble that only the earlier text has is different
      Given the comparison of the texts of 2015/1998 of 15 November 2015 and of 16 February 2020
      Then no recital is different

    # The preamble of the later text has only its two formulas: the parties and "HAVE AGREED".
    Example: A later text with a preamble that has no citations and no recitals
      Given the texts of 22004A1204(01) of 31 January 2014 and of 1 January 2026
      Then the later text has no preamble

  Rule: what-a-word-is · A word has a letter or a digit
    # @start region="what-a-word-is"
    Spaces and punctuation alone are not words. A difference counts only its words.
    # @end

    Example: The words of an inserted paragraph
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      When the reader reads the difference at the inserted article 100 paragraph 3
      Then it inserts 84 words

  Rule: what-the-edits-show · What the edits show
    # @start region="what-the-edits-show"
    A changed occurrence shows the words of the later text, and the words of the earlier text
    deleted where they were. An inserted occurrence shows all its words inserted. A deleted
    occurrence shows all its words deleted, as the earlier text has them.
    # @end

    Example: Words deleted in a point
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      When the reader reads the difference at the changed point 12.6.2
      Then it deletes "1 October 2025"

    Example: Words inserted in a point, after the words that they replace
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      When the reader reads the difference at the changed point 12.6.2
      Then it inserts "31 December 2026" immediately after "1 October 2025"

    Example: An inserted paragraph
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      When the reader reads the difference at the inserted article 100 paragraph 3
      Then it inserts all its words

    Example: A deleted point
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 7 June 2017
      When the reader reads the difference at the deleted point 12.7.1.4
      Then it deletes all its words

  Rule: replaced-phrase · A replaced phrase
    # @start region="replaced-phrase"
    A replaced phrase reads as one deletion and one insertion, not as a deletion and an insertion
    for each word. An inserted phrase stays whole, though a word of it is also in the words around
    it.
    # @end

    Example: A phrase replaced in a point
      Given the comparison of the texts of 2015/1998 of 1 January 2026 and of 22 March 2026
      When the reader reads the difference at the changed point 12.9.1.8
      Then it deletes "by use of free running or remote explosive scent tracing method"
      And it inserts "only for the methodology and the area(s) for which it has been approved"

    Example: An inserted phrase stays whole
      Given the comparison of the texts of 2015/1998 of 31 December 2021 and of 1 January 2026
      When the reader reads the difference at the changed appendix 3-B indent 9
      Then it inserts "Republic of Serbia, in regard to Belgrade Nikola Tesla Airport"

  Rule: formula-is-one-piece · A formula is one piece
    # @start region="formula-is-one-piece"
    The comparison compares a formula whole, not symbol by symbol: its symbols alone do not read.
    An inserted formula shows inserted whole.
    # @end

    Example: A formula inserted in an article
      Given the texts of Decision 2005/7 as adopted and of 15 October 2013
      When the reader reads the difference at the changed article 2
      Then it inserts a formula whole

    Example: A formula replaced in a point
      Given the texts of 692/2008 of 1 July 2013 and of 4 February 2015
      When the reader reads the difference at the changed annex I point 3.1.2.2
      Then it replaces a formula whole

  Rule: image-is-one-piece · An image is one piece
    # @start region="image-is-one-piece"
    The comparison reads an image as one piece. The piece is the file of the image. Thus a changed
    inline image shows whole as deleted, then whole as inserted.
    # @end

    Example: An inline image with a different image file shows whole as deleted
      Given an article with inline image "old.tif"
      And a later article with inline image "new.tif"
      When the reader compares the two articles
      Then it deletes image "old.tif"

    Example: The new inline image shows whole as inserted, after the old image
      Given an article with inline image "old.tif"
      And a later article with inline image "new.tif"
      When the reader compares the two articles
      Then it inserts image "new.tif" immediately after image "old.tif"

    Example: An inline image with the same image file stays, and a changed word next to it shows its edit
      Given an article with paragraph "See old" and inline image "same.tif"
      And a later article with paragraph "See new" and inline image "same.tif"
      When the reader compares the two articles
      Then it keeps image "same.tif"
      And it deletes "old"
      And it inserts "new"
      And it deletes and inserts nothing else

  Rule: image-shows-before-and-after · A changed image shows as deleted and inserted
    # @start region="image-shows-before-and-after"
    The comparison reads the file of a figure as one piece. When the image file changes, the old
    image shows as deleted and the new image shows as inserted, not edits in one image. When only
    the caption of a figure changes, the figure stays and its caption shows edits.
    # @end

    Example: A figure in an article has a different image file
      Given an article with figure "old.tif" and caption "Diagram"
      And a later article with figure "new.tif" and caption "Diagram"
      When the reader compares the two articles
      Then it deletes image "old.tif"
      And it inserts image "new.tif"

    Example: A figure with the same file keeps the figure and edits its caption
      Given an article with figure "same.tif" and caption "Diagram 1"
      And a later article with figure "same.tif" and caption "Diagram 2"
      When the reader compares the two articles
      Then it keeps image "same.tif"
      And it deletes "1"
      And it inserts "2"

  Rule: block-with-a-figure-compares-by-its-pieces · A block that holds a figure compares by its pieces
    # @start region="block-with-a-figure-compares-by-its-pieces"
    The comparison reads a block that holds a figure piece by piece. The figure stays in its
    place. The words around the figure show their edits word by word.
    # @end

    Example: A figure in a quotation with only a changed caption edits its caption
      Given an article with a quotation of figure "same.tif" and caption "Diagram 1"
      And a later article with a quotation of figure "same.tif" and caption "Diagram 2"
      When the reader compares the two articles
      Then it keeps image "same.tif"
      And it deletes "1"
      And it inserts "2"

    Example: A list item holds a figure and words, and one word that is not in the figure changes
      Given an article with a list item holding figure "same.tif" and words "Keep old text."
      And a later article with a list item holding figure "same.tif" and words "Keep new text."
      When the reader compares the two articles
      Then it keeps image "same.tif"
      And it deletes "old"
      And it inserts "new"
      And it deletes and inserts nothing else

    Example: A table cell holds a figure, and only the caption changes
      Given an article with a table cell holding figure "same.tif" and caption "Diagram 1"
      And a later article with a table cell holding figure "same.tif" and caption "Diagram 2"
      When the reader compares the two articles
      Then it keeps image "same.tif"
      And it deletes "1"
      And it inserts "2"

    Example: A paragraph has no figure in the earlier text and has a figure in the later text
      Given an article with paragraph "First sentence."
      And a later article with paragraph "First sentence." and figure "added.tif"
      When the reader compares the two articles
      Then it inserts image "added.tif"
      And it does not edit "First sentence."

  Rule: words-of-a-figure · The words of a figure
    # @start region="words-of-a-figure"
    An image counts as one word, and each word of its caption and its description counts as a word.
    # @end

    Example: A figure with a caption and a description counts its image and their words
      Given an article with paragraph "Intro."
      And a later article with paragraph "Intro.", figure "fig.tif", caption "First second" and description "Third fourth fifth"
      When the reader compares the two articles
      Then it inserts 6 words

  Rule: deleted-text-is-where-it-was · Deleted text is where it was
    # @start region="deleted-text-is-where-it-was"
    A deleted block or occurrence shows where it was in the earlier text, before the insertion in
    its place. Each view of the comparison shows it there.
    # @end

    Example: A deleted paragraph before the points inserted in its place
      Given the comparison of the texts of 2015/1998 of 29 February 2016 and of 16 February 2020
      When the reader reads the difference at the changed point 11.4.2
      Then it deletes
        """
        The results of testing shall be provided to the person and recorded, and may be taken into
        consideration as part of the recertification or reapproval process.
        """
      And it inserts "(a)" immediately after it

    Example: A deleted subparagraph before the occurrence inserted in its place
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      When the reader reads the deleted difference with eId "art_74/par_1/sub_2"
      Then the next difference is an inserted occurrence in article 74 paragraph 1

    Example: A deleted subparagraph that was first in its paragraph
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      When the reader reads the deleted difference with eId "art_74/par_1/sub_1"
      Then it is first in article 74 paragraph 1

    Example: A deleted point after the point before it
      Given the comparison of the texts of Directive 2013/36 of 17 January 2025 and of 11 January 2026
      When the reader reads the difference at the deleted article 2 paragraph 5 point (24)
      Then it is after article 2 paragraph 5 point (23)

  # The decisions of the viewer

  Rule: a-cell-gets-or-loses-its-value · A cell that gets or loses its value
    # @start region="a-cell-gets-or-loses-its-value"
    A changed cell that is empty in one text and has words in the other gets or loses its value. A
    different change of a cell is a change of its words.
    # @end

    Example: An empty cell that has words in the later text
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 19 June 2011
      And the difference at the changed annex I point 2.4.1
      Then the cell in row 11, column 8 gets or loses its value

    Example: A cell with words that is empty in the later text
      Given the comparison of the texts of 692/2008 of 31 July 2008 and of 19 June 2011
      And the difference at the changed annex I point 2.4.1
      Then the cell in row 1, column 1 gets or loses its value

    Example: A cell with different words in the later text
      Given the comparison of the texts of 2018/2019 of 20 February 2025 and of 23 June 2025
      And the difference at the changed annex point 1
      Then the cell in row 5, column 2 has a change of its words
