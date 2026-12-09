# SPDX-License-Identifier: MIT
Feature: The text of a version
  The text of a version in a language: the viewer makes it from the Formex that Cellar has for the
  version in that language. The ingest module makes each text.

  Rule: the-formex-of-a-different-document · The viewer refuses the Formex of a different document
    A reader must not read the text of one version with the date of a different version. Sometimes
    Cellar files the Formex of one document with the CELEX number of a different document. The
    viewer refuses the Formex in these cases:
    - It is the Formex of a different version of the consolidation: it is a consolidated text, and
      the date on which it starts is not the date in the CELEX number.
    - It is the Formex of a document of a different type: it is a consolidated text with the CELEX
      number of a document of the Official Journal, or it is a document of the Official Journal with
      the CELEX number of a consolidated version.

    After the refusal, the viewer does not try again to make the text.

    Example: The Formex of a different version of the consolidation
      Given Cellar files the English Formex of the consolidated text of 1 October 2016 with the number 02013D0255-20160529
      Then the viewer refuses it as the Formex of a different document
      And the viewer does not try again

    Example: A corrigendum with the number of a consolidated version
      Given Cellar files the English Formex of a corrigendum from the Official Journal with the number 01997L0024-20131211
      Then the viewer refuses it as the Formex of a different document
      And the viewer does not try again
