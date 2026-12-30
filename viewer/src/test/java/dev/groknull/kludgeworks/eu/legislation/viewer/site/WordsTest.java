// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ibm.icu.text.MessageFormat;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * Tests the words of the viewer: the bundles, and how {@link Words} puts a {@link Message} into
 * words. The tests have their own English messages. Each other language of the tests has none, and
 * thus shows them in English, with its own days and lists.
 */
class WordsTest {
  private static final Properties MESSAGES = new Properties();

  static {
    MESSAGES.setProperty("acts", "{count, plural, one {# act} other {# acts}}");
    MESSAGES.setProperty("day", "On {on}");
    MESSAGES.setProperty("changed", "{act} changed. {see}");
    MESSAGES.setProperty("see", "See it");
    MESSAGES.setProperty("by", "By {acts}");
    MESSAGES.setProperty("state", "{tense, select, past {It applied.} other {It applies.}}");
    MESSAGES.setProperty("made", "{form, select, plain {{acts}} other {{did} by {acts}}}");
    MESSAGES.setProperty("title", "History on {day}");
  }

  private static final Locale DUTCH = Locale.forLanguageTag("nl");
  private static final Words WORDS = words(Locale.UK);

  @ParameterizedTest
  @ValueSource(strings = {Words.BUNDLE, Words.SCRIPTS})
  void everyBundleHasTheKeysOfTheEnglishBundle(String base) throws IOException {
    var english = Words.bundle(base, "en").stringPropertyNames();

    assertThat(english).isNotEmpty();
    assertThat(bundles(base))
        .allSatisfy((language, bundle) ->
            assertThat(bundle.stringPropertyNames())
                .as("the keys of %s_%s.properties", base, language)
                .containsExactlyInAnyOrderElementsOf(english));
  }

  @ParameterizedTest
  @ValueSource(strings = {Words.BUNDLE, Words.SCRIPTS})
  void everyMessageOfEveryBundleIsAPatternOfIcu(String base) throws IOException {
    var all = new TreeMap<>(bundles(base));
    all.put("", Words.bundle(base, "en"));
    assertThat(all)
        .allSatisfy((language, bundle) -> {
          var file = base + (language.isEmpty() ? "" : "_" + language);
          assertThat(bundle)
              .allSatisfy((key, message) ->
                  assertThat(new MessageFormat((String) message).toPattern())
                      .as("%s in %s.properties", key, file)
                      .isNotNull());
        });
  }

  @Test
  void choosesThePluralFormFromTheNumber() {
    assertThat(said(Message.of("acts").with("count", 1))).isEqualTo("1 act");
    assertThat(said(Message.of("acts").with("count", 3))).isEqualTo("3 acts");
  }

  @Test
  void showsADayInTheWordsOfTheLanguage() {
    var day = Message.of("day").with("on", LocalDate.of(2021, 3, 12));

    assertThat(said(WORDS, day)).isEqualTo("On 12 March 2021");
    assertThat(said(words(DUTCH), day)).isEqualTo("On 12 maart 2021");
  }

  @Test
  void showsADayWithTheMonthInShort() {
    assertThat(said(Message.of("title").with("day", new ShortDay(LocalDate.of(2022, 2, 14)))))
        .isEqualTo("History on 14 Feb 2022");
  }

  @Test
  void choosesAFormFromAConstant() {
    assertThat(said(Message.of("state").with("tense", Tense.PAST))).isEqualTo("It applied.");
    assertThat(said(Message.of("state").with("tense", Tense.PRESENT))).isEqualTo("It applies.");
  }

  /** A choice of a message of the tests. */
  private enum Tense {
    PAST,
    PRESENT
  }

  private enum Form {
    PLAIN,
    WITH_VERB
  }

  @Test
  void rendersLinksInsideSelectBranches() {
    var acts = List.of(Link.naming("/a", "2017/815"), Link.naming("/b", "2019/103"));
    var plain =
        Message.of("made").with("form", Form.PLAIN).with("acts", acts).with("did", "Replaced");
    var verb =
        Message.of("made").with("form", Form.WITH_VERB).with("acts", acts).with("did", "Replaced");

    assertThat(said(WORDS, plain))
        .isEqualTo("<a href=\"/a\">2017/815</a> and <a href=\"/b\">2019/103</a>");
    assertThat(said(WORDS, verb))
        .isEqualTo("Replaced by <a href=\"/a\">2017/815</a> and <a href=\"/b\">2019/103</a>");
  }

  @Test
  void escapesDataAndKeepsALinkALink() {
    var message =
        Message.of("changed")
            .with("act", "A & <b>")
            .with("see", Link.saying("/compare?from=1&to=2", Message.of("see")));

    assertThat(said(message))
        .isEqualTo("A &amp; &lt;b&gt; changed. <a href=\"/compare?from=1&amp;to=2\">See it</a>");
  }

  @Test
  void showsAListAsTheLanguageJoinsIt() {
    var acts =
        List.of(
            Link.naming("/a", "2017/815"),
            Link.naming("/b", "2019/103"),
            Link.naming("/c", "2021/255"));

    assertThat(said(WORDS, Message.of("by").with("acts", acts)))
        .isEqualTo(
            "By <a href=\"/a\">2017/815</a>, <a href=\"/b\">2019/103</a> and"
                + " <a href=\"/c\">2021/255</a>");
  }

  @Test
  void saysAMessageInItsOwnLanguage() {
    var article = Message.of("day").with("on", LocalDate.of(2021, 3, 12));

    assertThat(said(WORDS, article.in(DUTCH))).isEqualTo("On 12 maart 2021");
  }

  @Test
  void aMessageForAnAttributeIsTextAndHasNoLink() {
    assertThat(WORDS.text(Message.of("changed").with("act", "A & B").with("see", "there")))
        .isEqualTo("A & B changed. there");
    assertThatThrownBy(() ->
            WORDS.text(
                Message.of("changed").with("act", "A").with("see", Link.naming("/a", "there"))))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void thePseudoLanguageMarksTheWordsAndNotTheData() {
    var pseudo = Words.pseudo();

    assertThat(pseudo.language()).isEqualTo("en-XA");
    assertThat(pseudo.text(Message.of("act.which.after").with("act", "air")))
        .isEqualTo("Áf́t́éŕ air.");
  }

  @Test
  void givesTheScriptsTheirMessagesWithoutTheSyntaxOfIcu() {
    var scripts = new Properties();
    scripts.setProperty("tag", "It''s {act}");
    scripts.setProperty("show", "show");
    var main = new Properties();
    main.setProperty("site.name", "Not for a script");

    assertThat(
            Words.in(Locale.UK, (base, _) -> Words.SCRIPTS.equals(base) ? scripts : main).scripts())
        .containsExactly(Map.entry("show", "show"), Map.entry("tag", "It's {act}"));
  }

  @Test
  void aMessageForAScriptHasNoPlural() {
    var scripts = new Properties();
    scripts.setProperty("rows", "{rows, plural, one {# row} other {# rows}}");

    assertThatThrownBy(() ->
            Words.in(
                    Locale.UK, (base, _) -> Words.SCRIPTS.equals(base) ? scripts : new Properties())
                .scripts())
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("rows");
  }

  @Test
  void theScriptsOfThePagesGetTheirWordsFromTheBundle() {
    assertThat(Words.in(Locale.UK).scripts())
        .containsEntry("act.step", "Change {step} of {count}")
        .containsEntry("image", "[image]");
    assertThat(Words.pseudo().scripts().get("act.step"))
        .isNotEqualTo("Change {step} of {count}")
        .endsWith(" {count}")
        .matches(marked -> "Change {step} of {count}".equals(marked.replace("\u0301", "")));
  }

  @Test
  void aMessageWithNoWordsInAnyBundleFails() {
    assertThatThrownBy(() -> WORDS.text("no.such.message"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("no.such.message")
        .hasMessageContaining(Words.BUNDLE);
  }

  @Test
  void theReaderGetsTheLanguageChosenThenThatOfTheBrowserThenEnglish() {
    assertThat(Words.of(null, List.of()).language()).isEqualTo("en-GB");
    assertThat(Words.of(null, List.of(Locale.FRENCH, Locale.US)).language()).isEqualTo("en-GB");
    assertThat(Words.of("nl", List.of(Locale.GERMAN)).language()).isEqualTo("en-GB");
    assertThat(Words.of("en-XA", List.of()).language()).isEqualTo("en-XA");
    assertThat(Words.of("not a tag", List.of()).language()).isEqualTo("en-GB");
  }

  private static Words words(Locale language) {
    return Words.in(
        language,
        (base, name) ->
            Words.BUNDLE.equals(base) && "en".equals(name) ? MESSAGES : new Properties());
  }

  private static String said(Message message) {
    return said(WORDS, message);
  }

  private static String said(Words words, Message message) {
    return Rendering.said(words, message);
  }

  /** The translations of bundle {@code base}, by their language. */
  private static Map<String, Properties> bundles(String base) throws IOException {
    var prefix = base + "_";
    var bundles = new TreeMap<String, Properties>();
    Arrays.stream(
            new PathMatchingResourcePatternResolver()
                .getResources("classpath*:" + prefix + "*.properties"))
        .map(resource -> Objects.requireNonNull(resource.getFilename()))
        .map(name -> name.substring(prefix.length(), name.length() - ".properties".length()))
        .forEach(language -> bundles.put(language, Words.bundle(base, language)));
    return bundles;
  }
}
