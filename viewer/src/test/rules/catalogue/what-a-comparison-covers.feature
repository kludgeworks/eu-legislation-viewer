# SPDX-License-Identifier: MIT
Feature: What a comparison covers
  Which two versions a comparison is between, and which acts it shows. A comparison compares the
  law on two days, From and To, in a language. The days are those of the timeline of the act in
  the language.

  @principle:one-version-unchanged
  Rule: a-comparison-is-of-two-versions · A comparison is of two versions
    # @start region="a-comparison-is-of-two-versions"
    A comparison is between the first days of two versions, the earlier first.
    # @end

    Example: The first days of two versions
      Given the act 2015/1998 as Cellar has it
      Then a comparison is of the versions of 29 February 2016 and of 7 June 2017

    Example: A day that starts no version
      Given the act 2015/1998 as Cellar has it
      Then no comparison is at 3 June 2017 and 7 June 2017

    Example: The later version first
      Given the act 2015/1998 as Cellar has it
      Then no comparison is at 7 June 2017 and 29 February 2016

  @principle:one-version-unchanged
  Rule: one-version-a-day-in-each-language · One version a day in each language
    # @start region="one-version-a-day-in-each-language"
    The original text and a consolidation can start on the same day in different languages. The
    version of a day is the one in the reader's language.
    # @end

    Example: The original text and a consolidation of the same day
      Given the act Directive 2013/36 as Cellar has it
      Then in Croatian, the version of 17 July 2013 is the original text
      And in English, the version of 17 July 2013 is the consolidation

  Rule: the-acts-a-version-includes · The acts that a version includes
    # @start region="the-acts-a-version-includes"
    A version includes these acts:
    - the acts that Cellar lists for it
    - the acts that its own text tags first: no earlier version includes them, by Cellar's list or
      by the tags of an earlier text that the viewer makes

    The text tags an act at a provision, at a deleted provision that it keeps, at its title, or
    elsewhere in the text. If the viewer does not make a text, only Cellar's list counts for it.
    # @end

    Example: An act that the text tags before Cellar lists it
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then Cellar lists Corrigendum 5 to 767/2008 for the version of 29 December 2017
      And the version of 29 December 2017 includes Corrigendum 5 to 767/2008, 2017/2226

    Example: A text that the viewer does not make
      Given the act 767/2008 as Cellar has it
      Then the version of 29 December 2017 includes Corrigendum 5 to 767/2008

    Example: An act that Cellar lists for an earlier version
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      But the viewer does not make the text of 29 December 2017
      Then Cellar's list for the version of 11 June 2019 has 2017/2226
      And the text of 11 June 2019 names 2017/2226
      And the version of 11 June 2019 includes 2017/2226 one time
      And the text of 3 August 2021 names 2017/2226
      But the version of 3 August 2021 does not include 2017/2226

    Example: An act that the text tags only at deleted provisions that it keeps
      Given the act 2018/2019 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the text of 20 February 2025 tags 2019/2072 only at deleted provisions that it keeps

  @principle:a-corrigendum-corrects
  @principle:acts-between-the-texts
  Rule: the-acts-between-two-versions · The acts between two versions
    # @start region="the-acts-between-two-versions"
    The acts between two versions are the acts that the versions after From include. To is the
    last of these versions. The acts are in the order of the versions. They include corrigenda. The
    amending acts between two days do not include the corrigenda.
    # @end

    Example: An act that a version between includes, and a corrigendum
      Given the act 767/2008 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the acts between the versions of 18 October 2013 and of 29 December 2017 include 2017/2226
      And the acts between the versions of 18 October 2013 and of 29 December 2017 include Corrigendum 5 to 767/2008
      But the amending acts between 18 October 2013 and 29 December 2017 do not include Corrigendum 5 to 767/2008

    Example: The acts of two versions, in the order of the versions
      Given the act 2015/1998 as Cellar has it
      And the viewer makes its texts where the converter has a sample
      Then the acts between the versions of 1 April 2020 and of 15 March 2021 have this order: 2020/910, 2019/413, 2021/255
      And the acts between the versions of 1 April 2020 and of 22 March 2026 include 2026/449
      But the acts between the versions of 1 April 2020 and of 15 March 2021 do not include 2026/449

    Example: A text that the viewer does not make
      Given the act 767/2008 as Cellar has it
      Then the acts between the versions of 18 October 2013 and of 29 December 2017 do not include 2017/2226

  @principle:acts-between-the-texts
  Rule: one-act-between-the-versions · The changes of one act
    # @start region="one-act-between-the-versions"
    A comparison can show the changes of one act only if that act is between its two versions.
    # @end

    Example: An act between the versions, and one that is not
      Given the act 2015/1998 as Cellar has it
      Then a comparison of the versions of 29 February 2016 and of 7 June 2017 can show the changes of 2017/815 only
      But a comparison of the versions of 29 February 2016 and of 7 June 2017 cannot show the changes of 2021/255 only
