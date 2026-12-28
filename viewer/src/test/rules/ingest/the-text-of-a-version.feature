# SPDX-License-Identifier: MIT
Feature: The text of a version
  The text of a version in a language: the viewer makes it from the Formex that Cellar has for the
  version in that language. The ingest module makes each text.

  # A reader must not read the text of one version with the date of a different version.
  Rule: the-formex-of-a-different-document · The viewer refuses the Formex of a different document
    # @start region="the-formex-of-a-different-document"
    Sometimes Cellar files the Formex of one document with the CELEX number of a different document.
    The viewer refuses the Formex in these cases:
    - It is the Formex of a different version of the consolidation: it is a consolidated text, and
      the date on which it starts is not the date in the CELEX number.
    - It is the Formex of a document of a different type: one is a consolidated text, and the
      other is a document of the Official Journal.
    # @end

    Example: The Formex of a different version of the consolidation
      Given Cellar files the English Formex of the consolidated text of 1 October 2016 with the number 02013D0255-20160529
      Then the viewer refuses it as the Formex of a different document

    Example: A corrigendum with the number of a consolidated version
      Given Cellar files the English Formex of a corrigendum from the Official Journal with the number 01997L0024-20131211
      Then the viewer refuses it as the Formex of a different document

    Example: The Formex of a consolidated version with its own number
      Given Cellar files the English Formex of the consolidated text of 22 March 2026 with the number 02015R1998-20260322
      Then the viewer accepts it

    Example: The Formex of an act from the Official Journal with its own number
      Given Cellar files the English Formex of an act from the Official Journal with the number 32024R2867
      Then the viewer accepts it
