// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw;

import static java.util.function.Predicate.not;
import static org.assertj.core.api.Assertions.assertThat;

import com.google.devtools.build.runfiles.AutoBazelRepository;
import com.google.devtools.build.runfiles.Runfiles;
import dev.kludgeworks.eulaw.SourceLiterals.Literal;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Tests that the code that reads legal texts takes the names of legal-text from the generated
 * {@code ElementNames}, {@code AttributeNames} and {@code AttributeValues}, and does not write them
 * as strings. A generated name that the schema does not have does not compile, but a string does.
 *
 * <p>The names come from {@code legal-text.xsd}, so this test has no list of them. It reads the
 * packages of the target {@code :legal-text-readers}. In the other packages, words such as {@code
 * act} mostly have another meaning.
 */
@AutoBazelRepository
class LegalTextNamesTest {
  /** What declares a name or a value in the schema. */
  private static final Pattern DECLARED =
      Pattern.compile("<xs:(?:element|attribute|enumeration) (?:name|ref|value)=\"([^\"]+)\"");

  /** The calls whose strings are HTML, CSS, JSON or the names of messages. */
  private static final Set<String> OTHER_LANGUAGES =
      Set.of(
          "Fixed",
          "TagElement",
          "JsonSubTypes.Type",
          "JsonTypeInfo",
          "address",
          "attr",
          "block",
          "classes",
          "tag",
          "wrap");

  private static final Set<String> COLLECTIONS = Set.of("Set.of", "List.of", "setOf", "listOf");

  private static final Pattern SPACE = Pattern.compile(" ");

  private static final Pattern WORD = Pattern.compile("[A-Za-z]+");

  /** The literals that are right, each with its file and the reason. */
  private static final Map<String, String> EXCEPTIONS =
      Stream.of(
              exceptions(
                  "The start of the id of a row or a cell", "Difference.java t", "Tables.java t"),
              exceptions("A segment of the address of a difference", "DifferenceId.java deleted"),
              exceptions(
                  "An attribute of a fold of rows, which is not in legal-text",
                  "RowFolds.java table",
                  "RowFolds.java columns"),
              exceptions(
                  "A tag of HTML",
                  "RunningText.java b",
                  "RunningText.java i",
                  "RunningText.java u",
                  "RunningText.java sup",
                  "RunningText.java sub"),
              exceptions(
                  "An attribute of HTML",
                  "Rows.java href",
                  "RowElement.kt id",
                  "LegalAddress.kt href",
                  "LegalAddress.kt src"),
              exceptions("The name of a provision without an eId", "LegalText.kt title"),
              exceptions(
                  "An element of MathML",
                  "Rows.java mfrac",
                  "Rows.java mroot",
                  "Rows.java mrow",
                  "Rows.java msqrt",
                  "Rows.java msub",
                  "Rows.java msubsup",
                  "Rows.java msup",
                  "Rows.java mover",
                  "Rows.java munder",
                  "Rows.java munderover"),
              exceptions(
                  "The scheme of an address",
                  "LegalAddress.kt http",
                  "LegalAddress.kt https",
                  "LegalAddress.kt mailto",
                  "LegalAddress.kt ftp",
                  "LegalAddress.kt tel",
                  "LegalAddress.kt urn"))
          .flatMap(each -> each.entrySet().stream())
          .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));

  private static List<Literal> literals = List.of();
  private static Set<String> names = Set.of();

  @BeforeAll
  static void readTheSources() throws IOException {
    var runfiles =
        Runfiles.preload().withSourceRepository(AutoBazelRepository_LegalTextNamesTest.NAME);
    names =
        DECLARED
            .matcher(
                Files.readString(Path.of(runfiles.rlocation(System.getProperty("legal-text.xsd")))))
            .results()
            .map(declared -> declared.group(1))
            .collect(Collectors.toUnmodifiableSet());
    var found = new ArrayList<Literal>();
    for (var source :
        SPACE.splitAsStream(System.getProperty("viewer.legal-text-readers")).toList()) {
      var path = Path.of(runfiles.rlocation(source));
      found.addAll(SourceLiterals.of(path, Files.readString(path)));
    }
    literals = List.copyOf(found);
  }

  @Test
  void readsTheSchemaAndTheSourcesOfBothLanguages() {
    assertThat(names).contains("footnoteRef", "eId", "xml:lang", "article");
    assertThat(literals).extracting(Literal::file).contains("PublicTexts.java", "LegalText.kt");
  }

  @Test
  void noStringIsANameOfTheSchema() {
    assertThat(literals)
        .filteredOn(literal -> names.contains(literal.value()))
        .filteredOn(not(LegalTextNamesTest::isRight))
        .as("use ElementNames, AttributeNames or AttributeValues")
        .isEmpty();
  }

  @Test
  void noListCaseOrComparisonHasANameThatTheSchemaDoesNotHave() {
    assertThat(literals)
        .filteredOn(LegalTextNamesTest::looksLikeAName)
        .filteredOn(literal -> !names.contains(literal.value()))
        .filteredOn(not(LegalTextNamesTest::isRight))
        .as("legal-text has no element with this name")
        .isEmpty();
  }

  @Test
  void eachExceptionIsNecessary() {
    var unused = new HashSet<>(EXCEPTIONS.keySet());
    literals.stream().map(Literal::key).forEach(unused::remove);

    assertThat(unused).isEmpty();
  }

  private static Map<String, String> exceptions(String reason, String... keys) {
    return Arrays.stream(keys)
        .collect(Collectors.toUnmodifiableMap(Function.identity(), key -> reason));
  }

  private static boolean isRight(Literal literal) {
    return OTHER_LANGUAGES.contains(literal.call()) || EXCEPTIONS.containsKey(literal.key());
  }

  private static boolean looksLikeAName(Literal literal) {
    return WORD.matcher(literal.value()).matches()
        && (literal.isCaseLabel()
            || literal.isComparedWithName()
            || COLLECTIONS.contains(literal.call()));
  }
}
