// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.build.rules;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

/** Rule records and their features for {@link RuleDocsTest}: each record but two has one fault. */
final class DocFixtures {
  static final String RULES = "fixture.Rules$";

  private static final String SOURCE =
      """
      package fixture;

      final class Rules {
        /**
         * The first rule is correct.
         *
         * {@snippet lang="properties" file="fixture/ages.feature" region="the-first-rule"}
         */
        record TheFirstRule(int age) {}

        /**
         * The file is the feature of a different rule.
         *
         * {@snippet lang="properties" file="fixture/ages.feature" region="a-weight"}
         */
        record AWeight(int weight) {}

        /**
         * The file has no region of this name.
         *
         * {@snippet lang="properties" file="fixture/ages.feature" region="the-second-rule"}
         */
        record TheSecondRule(int age) {}

        /**
         * The region is the name of a different rule.
         *
         * {@snippet lang="properties" file="fixture/sizes.feature" region="a-weight"}
         */
        record ASize(int size) {}

        /**
         * The region mark is below a different rule.
         *
         * {@snippet lang="properties" file="fixture/sizes.feature" region="a-height"}
         */
        record AHeight(int height) {}

        /** The record has no snippet. */
        record ALength(int length) {}

        /**
         * The end mark is below the first example.
         *
         * {@snippet lang="properties" file="fixture/sizes.feature" region="a-width"}
         */
        record AWidth(int width) {}

        /**
         * The region has no end mark.
         *
         * {@snippet lang="properties" file="fixture/sizes.feature" region="a-depth"}
         */
        record ADepth(int depth) {}

        /**
         * The snippets are text: {@code {@snippet lang="properties" file="fixture/sizes.feature"
         * region="a-code"}}. <!-- {@snippet lang="properties" file="fixture/sizes.feature"
         * region="a-code"} -->
         */
        record ACode(int code) {}

        record Sizes(int size) {}

        /**
         * A metarule has no snippet.
         *
         * {@snippet lang="properties" file="fixture/ages.feature" region="the-first-rule"}
         */
        record Ages(int age) {}

        /**
         * The javadoc tool reads region marks only with the lang properties.
         *
         * {@snippet lang="java" file="fixture/sizes.feature" region="a-lang"}
         */
        record ALang(int lang) {}

        /**
         * The snippet has no file.
         *
         * {@snippet lang="properties" region="a-no-file"}
         */
        record ANoFile(int file) {}

        /**
         * The snippet has no region.
         *
         * {@snippet lang="properties" file="fixture/sizes.feature"}
         */
        record ANoRegion(int region) {}

        /**
         * The record has two snippets.
         *
         * {@snippet lang="properties" file="fixture/sizes.feature" region="a-two"}
         *
         * {@snippet lang="properties" file="fixture/sizes.feature" region="a-two"}
         */
        record ATwo(int two) {}

        /**
         * The region mark is in the statement, not in a comment line.
         *
         * {@snippet lang="properties" file="fixture/sizes.feature" region="a-hidden"}
         */
        record AHidden(int hidden) {}

        /**
         * A copy is a size.
         *
         * {@snippet lang="properties" file="fixture/sizes.feature" region="a-copy"}
         */
        record ACopy(int copy) {}

        /**
         * The first sentence is a reason. The second is a reason. The third is too many.
         *
         * {@snippet lang="properties" file="fixture/sizes.feature" region="a-long"}
         */
        record ALong(int length) {}

        /**
         * The param says only its name.
         *
         * {@snippet lang="properties" file="fixture/sizes.feature" region="a-param"}
         *
         * @param param the param
         */
        record AParam(int param) {}

        /**
         * The line comment says the statement again.
         *
         * {@snippet lang="properties" file="fixture/sizes.feature" region="a-comment"}
         */
        record AComment(int comment) {
          // A comment is a size.
        }
      }
      """;

  private static final String AGES =
      """
      Feature: Ages

        Rule: the-first-rule · The first rule
          # @start region="the-first-rule"
          An age is a number.
          # @end

          Example: One
            Then it is told

        Rule: the-second-rule · The second rule
          An age is not a size.

          Example: Two
            Then it is told
      """;

  private static final String SIZES =
      """
      Feature: Sizes

        Rule: a-size · A size
          # @start region="a-height"
          A height is a size.
          # @end

          Example: One
            Then it is told

        Rule: a-weight · A weight
          # @start region="a-weight"
          A weight is not a size.
          # @end

          Example: Two
            Then it is told

        Rule: a-height · A height
          A height is a length.

          Example: Three
            Then it is told

        Rule: a-length · A length
          # @start region="a-length"
          A length is a size.
          # @end

          Example: Four
            Then it is told

        Rule: a-width · A width
          # @start region="a-width"
          A width is a size.

          Example: Five
            Then it is told
          # @end

        Rule: a-depth · A depth
          # @start region="a-depth"
          A depth is a size.

          Example: Six
            Then it is told

        Rule: a-code · A code
          # @start region="a-code"
          A code is not a size.
          # @end

          Example: Seven
            Then it is told

        Rule: a-lang · A lang
          # @start region="a-lang"
          A lang is not a size.
          # @end

          Example: Eight
            Then it is told

        Rule: a-no-file · A file
          # @start region="a-no-file"
          A file is not a size.
          # @end

          Example: Nine
            Then it is told

        Rule: a-no-region · A region
          # @start region="a-no-region"
          A region is not a size.
          # @end

          Example: Ten
            Then it is told

        Rule: a-two · Two
          # @start region="a-two"
          Two is a size.
          # @end

          Example: Eleven
            Then it is told

        Rule: a-hidden · A hidden mark
          The mark # @start region="a-hidden" is text.
          # @end

          Example: Twelve
            Then it is told

        Rule: a-copy · A copy
          # @start region="a-copy"
          A copy is a size.
          # @end

        Rule: a-long · A long Javadoc
          # @start region="a-long"
          A long Javadoc is a fault.
          # @end

        Rule: a-param · A param
          # @start region="a-param"
          A param is not a size.
          # @end

        Rule: a-comment · A comment
          # @start region="a-comment"
          A comment is a size.
          # @end
      """;

  private DocFixtures() {}

  /** Writes the source and the features into {@code root}. */
  static void write(Path root) throws IOException {
    var files =
        Map.of(
            "src/fixture/Rules.java", SOURCE,
            "rules/fixture/ages.feature", AGES,
            "rules/fixture/sizes.feature", SIZES);
    for (var each : files.entrySet()) {
      var path = root.resolve(each.getKey());
      Files.createDirectories(Objects.requireNonNull(path.getParent()));
      Files.writeString(path, each.getValue());
    }
  }
}
