// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.devtools.build.runfiles.AutoBazelRepository;
import com.google.devtools.build.runfiles.Runfiles;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.StringEntry;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import tools.jackson.databind.json.JsonMapper;

/**
 * Checks that every key in {@code words.properties} and {@code scripts.properties} is used by the
 * compiled application (Java and Kotlin) or its scripts, and that the two bundles share no keys. A
 * key that a script gives to {@code say} is checked by tsc ({@code //viewer/src/test/js:types}). A
 * key in Java has {@code @PropertyKey}, which only an IDE checks.
 */
@AutoBazelRepository
@NullMarked
class WordBundlesTest {

  private static final String VIEWER_CLASSES =
      "classpath*:dev/groknull/kludgeworks/eu/legislation/viewer/**/*.class";
  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static Set<String> wordKeys = Set.of();
  private static Set<String> scriptKeys = Set.of();
  private static Set<String> classStrings = Set.of();
  private static Set<String> jsStrings = Set.of();

  @BeforeAll
  static void inspectApplicationAndScripts() throws IOException {
    var resolver = new PathMatchingResourcePatternResolver();
    var classes = new HashSet<String>();
    scanClassStrings(resolver, VIEWER_CLASSES, classes);

    wordKeys = readBundleKeys("words.properties");
    scriptKeys = readBundleKeys("scripts.properties");
    classStrings = classes;
    jsStrings = readJsStrings();

    assertThat(wordKeys).isNotEmpty();
    assertThat(scriptKeys).isNotEmpty();
    assertThat(classStrings).isNotEmpty();
    assertThat(jsStrings).isNotEmpty();
  }

  @Test
  void everyKeyInWordsPropertiesIsUsed() {
    var unused = wordKeys.stream().filter(key -> !classStrings.contains(key)).toList();

    assertThat(unused).as("unused keys in words.properties").isEmpty();
  }

  @Test
  void everyKeyInScriptsPropertiesIsUsed() {
    var unused =
        scriptKeys.stream()
            .filter(key -> !jsStrings.contains(key) && !classStrings.contains(key))
            .toList();

    assertThat(unused).as("unused keys in scripts.properties").isEmpty();
  }

  @Test
  void wordsAndScriptsBundlesShareNoKeys() {
    assertThat(wordKeys).doesNotContainAnyElementsOf(scriptKeys);
  }

  private static void scanClassStrings(
      PathMatchingResourcePatternResolver resolver, String pattern, Set<String> classes)
      throws IOException {
    for (Resource resource : resolver.getResources(pattern)) {
      if (resource.getURL().toExternalForm().contains("/src/test/")) {
        continue;
      }
      try (var in = resource.getInputStream()) {
        var parsed = ClassFile.of().parse(in.readAllBytes());
        for (var entry : parsed.constantPool()) {
          if (entry instanceof StringEntry literal) {
            classes.add(literal.stringValue());
          }
        }
      }
    }
  }

  private static Set<String> readBundleKeys(String resourceName) throws IOException {
    var bundle = new Properties();
    try (var reader =
        new InputStreamReader(
            new ClassPathResource(resourceName).getInputStream(), StandardCharsets.UTF_8)) {
      bundle.load(reader);
    }
    return new TreeSet<>(bundle.stringPropertyNames());
  }

  private static Set<String> readJsStrings() throws IOException {
    var runfile = Objects.requireNonNull(System.getProperty("viewer.js.strings"));
    var file = Path.of(runfiles().rlocation(runfile)).toFile();
    return Set.of(JSON.readValue(file, String[].class));
  }

  private static Runfiles runfiles() throws IOException {
    return Runfiles.preload().withSourceRepository(AutoBazelRepository_WordBundlesTest.NAME);
  }
}
