// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RuleDocsTest {
  @TempDir Path root;

  @Test
  void readsTheSnippetOfANestedRecordByItsBinaryName() throws IOException {
    DocFixtures.write(root);

    assertThat(
            RuleDocs.read(root.resolve("src"), List.of(applied("the-first-rule", "TheFirstRule"))))
        .extractingByKey(DocFixtures.RULES + "TheFirstRule")
        .extracting(RuleDocs.Doc::snippets)
        .isEqualTo(
            List.of(new RuleDocs.Snippet("properties", "fixture/ages.feature", "the-first-rule")));
  }

  @Test
  void findsNothingInACorrectSnippet() throws IOException {
    assertThat(snippets("the-first-rule", "TheFirstRule")).isEmpty();
  }

  @Test
  void findsASnippetFileThatIsNotTheFeatureOfTheRule() throws IOException {
    assertThat(snippets("a-weight", "AWeight"))
        .containsExactly(
            "Rules.AWeight: the snippet file fixture/ages.feature is not fixture/sizes.feature,"
                + " the feature of a-weight");
  }

  @Test
  void findsARegionThatTheFileDoesNotHave() throws IOException {
    assertThat(snippets("the-second-rule", "TheSecondRule"))
        .containsExactly(
            "Rules.TheSecondRule: the region the-second-rule is not in fixture/ages.feature");
  }

  @Test
  void findsARegionThatIsNotTheRuleName() throws IOException {
    assertThat(snippets("a-size", "ASize"))
        .containsExactly("Rules.ASize: the snippet region a-weight is not the rule name a-size");
  }

  @Test
  void findsARegionMarkBelowADifferentRule() throws IOException {
    assertThat(snippets("a-height", "AHeight"))
        .containsExactly(
            "Rules.AHeight: the region mark a-height in fixture/sizes.feature is not below the"
                + " Rule line of a-height and above its first Example");
  }

  @Test
  void findsARecordOfARuleWithNoSnippet() throws IOException {
    assertThat(snippets("a-length", "ALength"))
        .containsExactly(
            "Rules.ALength: the record of a-length has no snippet: add {@snippet"
                + " lang=\"properties\" file=\"fixture/sizes.feature\" region=\"a-length\"} to"
                + " its Javadoc");
  }

  @Test
  void findsAnEndMarkBelowTheFirstExample() throws IOException {
    assertThat(snippets("a-width", "AWidth"))
        .containsExactly(
            "Rules.AWidth: the region a-width in fixture/sizes.feature does not have exactly one"
                + " # @end below its mark and above the first Example of a-width");
  }

  @Test
  void findsARegionWithNoEndMark() throws IOException {
    assertThat(snippets("a-depth", "ADepth"))
        .containsExactly(
            "Rules.ADepth: the region a-depth in fixture/sizes.feature does not have exactly one"
                + " # @end below its mark and above the first Example of a-depth");
  }

  @Test
  void findsNoSnippetInCodeOrInAnHtmlComment() throws IOException {
    assertThat(snippets("a-code", "ACode"))
        .containsExactly(
            "Rules.ACode: the record of a-code has no snippet: add {@snippet"
                + " lang=\"properties\" file=\"fixture/sizes.feature\" region=\"a-code\"} to"
                + " its Javadoc");
  }

  @Test
  void findsNothingInAMetaruleWithNoSnippet() throws IOException {
    assertThat(snippets("sizes", "Sizes")).isEmpty();
  }

  @Test
  void findsAMetaruleWithASnippet() throws IOException {
    assertThat(snippets("ages", "Ages"))
        .containsExactly("Rules.Ages is a metarule: a metarule has no snippet");
  }

  @Test
  void findsASnippetLangThatIsNotProperties() throws IOException {
    assertThat(snippets("a-lang", "ALang"))
        .containsExactly("Rules.ALang: the snippet lang java is not properties");
  }

  @Test
  void findsASnippetWithNoFile() throws IOException {
    assertThat(snippets("a-no-file", "ANoFile"))
        .containsExactly("Rules.ANoFile has a snippet with no file attribute");
  }

  @Test
  void findsASnippetWithNoRegion() throws IOException {
    assertThat(snippets("a-no-region", "ANoRegion"))
        .containsExactly("Rules.ANoRegion has a snippet with no region attribute");
  }

  @Test
  void findsARecordWithTwoSnippets() throws IOException {
    assertThat(snippets("a-two", "ATwo"))
        .containsExactly("Rules.ATwo: the record of a-two has 2 snippets: a rule record has one");
  }

  @Test
  void findsARegionMarkThatIsNotACommentLine() throws IOException {
    assertThat(snippets("a-hidden", "AHidden"))
        .containsExactly("Rules.AHidden: the region a-hidden is not in fixture/sizes.feature");
  }

  @Test
  void findsNoCommentFaultInACorrectRecord() throws IOException {
    assertThat(comments("the-first-rule", "TheFirstRule")).isEmpty();
  }

  @Test
  void findsAJavadocSentenceThatSaysTheStatementAgain() throws IOException {
    assertThat(comments("a-copy", "ACopy"))
        .containsExactly("Rules.ACopy: the Javadoc says the statement again: A copy is a size.");
  }

  @Test
  void findsMoreThanTwoSentencesAboveTheSnippet() throws IOException {
    assertThat(comments("a-long", "ALong"))
        .containsExactly("Rules.ALong: the Javadoc has 3 sentences above the snippet");
  }

  @Test
  void findsAParamThatSaysOnlyItsName() throws IOException {
    assertThat(comments("a-param", "AParam"))
        .containsExactly("Rules.AParam: @param param says only its name");
  }

  @Test
  void findsALineCommentThatSaysTheStatementAgain() throws IOException {
    assertThat(comments("a-comment", "AComment"))
        .containsExactly(
            "Rules.AComment: a line comment says the statement again: A comment is a size.");
  }

  private List<String> comments(String name, String record) throws IOException {
    DocFixtures.write(root);
    var applied = List.of(applied(name, record));
    var features = root.resolve("rules");
    return RuleDocs.comments(
        features,
        RulesWiki.features(features),
        applied,
        RuleDocs.read(root.resolve("src"), applied));
  }

  private List<String> snippets(String name, String record) throws IOException {
    DocFixtures.write(root);
    var applied = List.of(applied(name, record));
    var features = root.resolve("rules");
    return RuleDocs.snippets(
        features,
        RulesWiki.features(features),
        applied,
        RuleDocs.read(root.resolve("src"), applied));
  }

  private static RulesApplied.Applied applied(String name, String record) {
    return new RulesApplied.Applied("", name, DocFixtures.RULES + record);
  }
}
