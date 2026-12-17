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
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Checks that every message key in {@code words.properties} and {@code scripts.properties} is used
 * by the compiled application, its templates or its scripts, and that script literals exist in
 * {@code scripts.properties}.
 */
@AutoBazelRepository
@NullMarked
class WordBundlesTest {

  private static final String JAR =
      "_main/viewer/src/main/java/dev/groknull/kludgeworks/eu/legislation/viewer/viewer-app.jar";
  private static final Pattern JS_LITERAL = Pattern.compile("\"([^\"\\\\\\n]*)\"|'([^'\\\\\\n]*)'");
  private static final Pattern JS_SAY =
      Pattern.compile("\\bsay\\(\\s*(?:\"([^\"\\\\\\n]*)\"|'([^'\\\\\\n]*)')");
  private static final Pattern DATA_KEY = Pattern.compile("data-key=\"([^\"\\\\\\n]+)\"");

  private static Set<String> wordKeys = Set.of();
  private static Set<String> scriptKeys = Set.of();
  private static Set<String> classStrings = Set.of();
  private static Set<String> jsStrings = Set.of();
  private static Set<String> jsSayLiterals = Set.of();

  @BeforeAll
  static void inspectApplicationJar() throws IOException {
    var words = new Properties();
    var scripts = new Properties();
    var classes = new HashSet<String>();
    var js = new HashSet<String>();
    var says = new HashSet<String>();

    try (var app = new ZipFile(Path.of(runfiles().rlocation(JAR)).toFile())) {
      var entries = app.entries();
      while (entries.hasMoreElements()) {
        var entry = entries.nextElement();
        var name = entry.getName();
        if (name.startsWith("BOOT-INF/classes/") && name.endsWith(".class")) {
          var className = name.substring("BOOT-INF/classes/".length());
          if (isApplicationOrTemplateClass(className)) {
            readClassStrings(app.getInputStream(entry).readAllBytes(), classes);
          }
        } else if (isApplicationOrTemplateJar(name)) {
          try (var jar = new ZipInputStream(app.getInputStream(entry))) {
            scanLibraryJar(jar, classes);
          }
        } else if ("BOOT-INF/lib/viewer-resources.jar".equals(name)) {
          try (var resources = new ZipInputStream(app.getInputStream(entry))) {
            scanResourcesJar(resources, words, scripts, js, says);
          }
        }
      }
    }

    wordKeys = new TreeSet<>(words.stringPropertyNames());
    scriptKeys = new TreeSet<>(scripts.stringPropertyNames());
    classStrings = classes;
    jsStrings = js;
    jsSayLiterals = says;

    assertThat(wordKeys).isNotEmpty();
    assertThat(scriptKeys).isNotEmpty();
    assertThat(classStrings).isNotEmpty();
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

  @Test
  void everyScriptLiteralCallExistsInScriptsProperties() {
    assertThat(jsSayLiterals).isNotEmpty();
    assertThat(jsSayLiterals)
        .as("literal keys passed to say(...) in static/js")
        .allSatisfy(key -> assertThat(scriptKeys).contains(key));
  }

  private static boolean isApplicationOrTemplateClass(String className) {
    return className.startsWith("dev/groknull/kludgeworks/eu/legislation/viewer/")
        || className.startsWith("gg/jte/generated/precompiled/");
  }

  private static boolean isApplicationOrTemplateJar(String entryName) {
    return entryName.startsWith("BOOT-INF/lib/dev.groknull.kludgeworks.eu.legislation.viewer")
        || entryName.startsWith("BOOT-INF/lib/viewer.src.main.kotlin.")
        || "BOOT-INF/lib/viewer.src.main.jte-jte.jar".equals(entryName);
  }

  private static void scanLibraryJar(ZipInputStream jar, Set<String> classes) throws IOException {
    for (ZipEntry entry = jar.getNextEntry(); entry != null; entry = jar.getNextEntry()) {
      var name = entry.getName();
      if (name.endsWith(".class") && isApplicationOrTemplateClass(name)) {
        readClassStrings(jar.readAllBytes(), classes);
      }
    }
  }

  private static void readClassStrings(byte[] bytes, Set<String> classes) {
    var parsed = ClassFile.of().parse(bytes);
    for (var entry : parsed.constantPool()) {
      if (entry instanceof StringEntry literal) {
        var value = literal.stringValue();
        classes.add(value);
        var key = DATA_KEY.matcher(value);
        while (key.find()) {
          classes.add(key.group(1));
        }
      }
    }
  }

  private static void scanResourcesJar(
      ZipInputStream resources,
      Properties words,
      Properties scripts,
      Set<String> js,
      Set<String> says)
      throws IOException {
    for (ZipEntry entry = resources.getNextEntry();
        entry != null;
        entry = resources.getNextEntry()) {
      var name = entry.getName();
      if ("words.properties".equals(name)) {
        words.load(new InputStreamReader(resources, StandardCharsets.UTF_8));
      } else if ("scripts.properties".equals(name)) {
        scripts.load(new InputStreamReader(resources, StandardCharsets.UTF_8));
      } else if (name.startsWith("static/js/") && name.endsWith(".js")) {
        var source = new String(resources.readAllBytes(), StandardCharsets.UTF_8);
        var literal = JS_LITERAL.matcher(source);
        while (literal.find()) {
          js.add(literal.group(1) != null ? literal.group(1) : literal.group(2));
        }
        var say = JS_SAY.matcher(source);
        while (say.find()) {
          says.add(say.group(1) != null ? say.group(1) : say.group(2));
        }
      }
    }
  }

  private static Runfiles runfiles() throws IOException {
    return Runfiles.preload().withSourceRepository(AutoBazelRepository_WordBundlesTest.NAME);
  }
}
