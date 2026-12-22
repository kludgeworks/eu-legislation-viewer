// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.bzl;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;

class RefasterNamePatternTest {
  // The pattern as it was when it was one regex by hand.
  static final String OLD_PATTERN =
      "(?!(?:Immutable[A-Za-z]*|Multimap|Preconditions|AssertJThrowingCallable|AssertJInteger|AssertJLong|JUnitToAssertJ)Rules[^A-Za-z]|StreamRules[^A-Za-z]StreamsStream|StringRules[^A-Za-z]StringsIsNullOrEmpty|ComparatorRules[^A-Za-z]Comparators(?:Max|Min)|StringRules[^A-Za-z]StringValueOfWithObject|OptionalRules[^A-Za-z]RefasterEmitCommentBeforeOptionalOfFilter).*";

  static final String NEW_PATTERN = System.getenv("REFASTER_NAME_PATTERN");

  @Test
  void selectsTheSameRulesAsTheOldPattern()
      throws ClassNotFoundException, IOException, URISyntaxException {
    var old = Pattern.compile(OLD_PATTERN);
    var current = Pattern.compile(NEW_PATTERN);
    var names = refasterRuleNames();

    var selected = names.stream().filter(name -> current.matcher(name).matches()).toList();

    assertThat(names).hasSizeGreaterThan(1000);
    assertThat(selected)
        .containsExactlyElementsOf(names.stream().filter(n -> old.matcher(n).matches()).toList());
    assertThat(selected).hasSizeBetween(1, names.size() - 1);
  }

  @Test
  void hasNoBackslashAndNoDollarSignBecauseBazelStripsBackslashes() {
    assertThat(NEW_PATTERN).doesNotContain("\\").doesNotContain("$");
  }

  /**
   * The names of the Refaster rules in the jar that holds Picnic's rules, as the check sees them.
   */
  static List<String> refasterRuleNames()
      throws ClassNotFoundException, IOException, URISyntaxException {
    var rules = Class.forName("tech.picnic.errorprone.refasterrules.ImmutableListRules");
    var jar = Path.of(rules.getProtectionDomain().getCodeSource().getLocation().toURI());
    try (var zip = new ZipFile(jar.toFile())) {
      return zip.stream()
          .map(ZipEntry::getName)
          .filter(name -> name.endsWith(".refaster"))
          .map(name ->
              name.substring(name.lastIndexOf('/') + 1, name.length() - ".refaster".length()))
          .sorted()
          .toList();
    }
  }
}
