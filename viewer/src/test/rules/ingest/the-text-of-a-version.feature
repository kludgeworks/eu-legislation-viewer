# SPDX-License-Identifier: MIT
Feature: The text of a version
  The text of a version in a language: the viewer makes it from the Formex that Cellar has for the
  version in that language. The ingest module makes each text.

  Rule: the-formex-of-another-document · The viewer refuses the Formex of another document
    A reader must not read the text of one version under the date of another version. Sometimes
    Cellar files the Formex of one document under the CELEX number of another document. The viewer
    refuses the Formex in these cases:
    - It is the Formex of another version of the consolidation: it is a consolidated text, and the
      date on which it starts is not the date in the CELEX number.
    - It is the Formex of a document of another kind: it is a consolidated text under the CELEX
      number of a document of the Official Journal, or it is a document of the Official Journal
      under the CELEX number of a consolidated version.

    The refusal is final: the viewer does not try again to make the text.

    Example: The Formex of another version of the consolidation
      Given Cellar files the English Formex of the consolidated text of 1 October 2016 under 02013D0255-20160529
      Then the viewer refuses it as the Formex of another document
      And the refusal is final

    Example: A corrigendum under the number of a consolidated version
      Given Cellar files the English Formex of a corrigendum from the Official Journal under 01997L0024-20131211
      Then the viewer refuses it as the Formex of another document
      And the refusal is final
