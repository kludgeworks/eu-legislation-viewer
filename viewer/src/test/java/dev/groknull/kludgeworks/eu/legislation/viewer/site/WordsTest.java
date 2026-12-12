// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ibm.icu.text.MessageFormat;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words.Part;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * Tests the words of the viewer: the bundles, and how {@link Words} puts a {@link Message} into
 * words. The tests have their own English messages and a few Dutch translations. Missing
 * translations use the English pattern with the selected language's days and lists.
 */
class WordsTest {
  private static final Properties MESSAGES = new Properties();
  private static final Properties DUTCH_MESSAGES = new Properties();

  static {
    MESSAGES.setProperty("acts", "{count, plural, one {# act} other {# acts}}");
    MESSAGES.setProperty("day", "On {on}");
    MESSAGES.setProperty("changed", "{act} changed. {see}");
    MESSAGES.setProperty("see", "See it");
    MESSAGES.setProperty("by", "By {acts}");
    MESSAGES.setProperty("state", "{tense, select, past {It applied.} other {It applies.}}");
    MESSAGES.setProperty("made", "{form, select, plain {{acts}} other {{did} by {acts}}}");
    MESSAGES.setProperty("title", "History on {day}");
    MESSAGES.setProperty("opens", "(opens {place})");
    MESSAGES.setProperty("journal.opens", "(opens EUR-Lex)");
    DUTCH_MESSAGES.setProperty("by", "Door {acts}");
    DUTCH_MESSAGES.setProperty("see", "Bekijk het");
    DUTCH_MESSAGES.setProperty("opens", "(opent {place})");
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
    all.forEach((language, bundle) ->
        bundle.forEach((key, pattern) ->
            assertThat(new MessageFormat((String) pattern).toPattern())
                .as("%s in %s%s.properties", key, base, language.isEmpty() ? "" : "_" + language)
                .isNotNull()));
  }

  @Test
  void choosesThePluralFormFromTheNumber() {
    assertThat(said(Message.of("acts").with("count", 1))).isEqualTo("1 act");
    assertThat(said(Message.of("acts").with("count", 3))).isEqualTo("3 acts");
  }

  @Test
  void resolvesThePluralAsSaidWords() {
    var message = Message.of("acts").with("count", 3);

    assertThat(WORDS.parts(message)).containsExactly(new Part.Said("3 acts"));
    assertThat(said(message)).isEqualTo("3 acts");
  }

  @Test
  void resolvesTheLanguageOverrideOfANestedMessage() {
    var day = Message.of("day").with("on", LocalDate.of(2021, 3, 12)).in(DUTCH);
    var message = Message.of("by").with("acts", day);

    assertThat(WORDS.parts(message))
        .containsExactly(new Part.Said("By On "), new Part.Said("12 maart 2021"));
    assertThat(said(message)).isEqualTo("By On 12 maart 2021");
  }

  @Test
  void resolvesAListWithALinkAndAMessage() {
    var message =
        Message.of("by").with("acts", List.of(Link.naming("/a", "2017/815"), Message.of("see")));

    assertThat(WORDS.parts(message))
        .containsExactly(
            new Part.Said("By "),
            new Part.Linked("/a", List.of(new Part.Data("2017/815")), null, null),
            new Part.Said(" and See it"));
    assertThat(said(message)).isEqualTo("By <a href=\"/a\">2017/815</a> and See it");
  }

  @Test
  void resolvesAlternativesWithCode() {
    var message = Message.of("by").with("acts", new Alternatives(List.of(new Code("A<B"), "C")));

    assertThat(WORDS.parts(message))
        .containsExactly(
            new Part.Said("By "), new Part.Coded("A<B"), new Part.Said(" or "), new Part.Data("C"));
    assertThat(said(message)).isEqualTo("By <code>A&lt;B</code> or C");
  }

  @Test
  void resolvesAnExternalLinkInTheLanguageOfItsMessage() {
    var link =
        Link.saying("/compare?from=1&to=2", Message.of("see"))
            .titled("Title \"A\" & <B>")
            .opening(Message.of("opens").with("place", "EUR-Lex"));
    var message = Message.of("by").with("acts", link).in(DUTCH);

    assertThat(WORDS.parts(message))
        .containsExactly(
            new Part.Said("Door "),
            new Part.Linked(
                "/compare?from=1&to=2",
                List.of(new Part.Said("Bekijk het")),
                "Title \"A\" & <B>",
                List.of(new Part.Said("(opent "), new Part.Data("EUR-Lex"), new Part.Said(")"))));
    assertThat(said(message))
        .isEqualTo(
            "Door <a href=\"/compare?from=1&amp;to=2\" title=\"Title &quot;A&quot; &amp;"
                + " &lt;B&gt;\" rel=\"external\">Bekijk het<span aria-hidden=\"true\">"
                + " ↗</span><span class=\"visually-hidden\"> (opent EUR-Lex)</span></a>");
  }

  /**
   * A link that says "EUR-Lex" and opens EUR-Lex does not say "EUR-Lex" again to a screen reader.
   */
  @Test
  void saysEurLexOneTime() {
    var href = "https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:32015R1998";
    var eurLex = Message.of("by").with("acts", Link.naming(href, "EUR-Lex").toEurLex());
    var number = Message.of("by").with("acts", Link.naming(href, "2015/1998").toEurLex());

    assertThat(WORDS.parts(eurLex))
        .containsExactly(
            new Part.Said("By "),
            new Part.Linked(href, List.of(new Part.Data("EUR-Lex")), null, List.of()));
    assertThat(WORDS.parts(number))
        .last()
        .isEqualTo(
            new Part.Linked(
                href,
                List.of(new Part.Data("2015/1998")),
                null,
                List.of(new Part.Said("(opens EUR-Lex)"))));
  }

  @Test
  void givesTheAnnouncementAsTextAndPreservesItsMarkupInSay() {
    var places = new Alternatives(List.of(new Code("A<B"), Link.naming("/a", "A & B")));
    var link =
        Link.saying("/compare?from=1&to=2", Message.of("see"))
            .titled("Title \"A\" & <B>")
            .opening(Message.of("opens").with("place", places));
    var message = Message.of("by").with("acts", link).in(DUTCH);

    assertThat(WORDS.parts(message))
        .containsExactly(
            new Part.Said("Door "),
            new Part.Linked(
                "/compare?from=1&to=2",
                List.of(new Part.Said("Bekijk het")),
                "Title \"A\" & <B>",
                List.of(
                    new Part.Said("(opent "),
                    new Part.Coded("A<B"),
                    new Part.Said(" of "),
                    new Part.Linked("/a", List.of(new Part.Data("A & B")), null, null),
                    new Part.Said(")"))));
    assertThat(said(message))
        .isEqualTo(
            "Door <a href=\"/compare?from=1&amp;to=2\" title=\"Title &quot;A&quot; &amp;"
                + " &lt;B&gt;\" rel=\"external\">Bekijk het<span aria-hidden=\"true\">"
                + " ↗</span><span class=\"visually-hidden\"> (opent <code>A&lt;B</code> of <a"
                + " href=\"/a\">A &amp; B</a>)</span></a>");
  }

  @Test
  void resolvesDataBeforeHtmlEscaping() {
    var message = Message.of("by").with("acts", "A < B & \"C\"");

    assertThat(WORDS.parts(message))
        .containsExactly(new Part.Said("By "), new Part.Data("A < B & \"C\""));
    assertThat(said(message)).isEqualTo("By A &lt; B &amp; \"C\"");
  }

  @Test
  void resolvesPseudoLanguageWordsAndData() {
    var pseudo = Words.pseudo();
    var message = Message.of("about.what.source").with("api", "air");
    var marked = pseudo.text(message);

    assertThat(pseudo.parts(message)).contains(new Part.Data("air"));
    assertThat(marked).isNotEqualTo(Words.in(Words.SOURCE).text(message));
    assertThat(said(pseudo, message)).isEqualTo(marked);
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
    var message = Message.of("about.what.source").with("api", "air");
    var marked = pseudo.text(message);
    assertThat(marked).isNotEqualTo(Words.in(Words.SOURCE).text(message)).endsWith(" air.");
    assertThat(marked.replace("\u0301", "")).isEqualTo(Words.in(Words.SOURCE).text(message));
  }

  @Test
  void givesTheScriptsTheirMessagesWithoutTheSyntaxOfIcu() {
    var scripts = new Properties();
    scripts.setProperty("tag", "It''s {act}");
    scripts.setProperty("show", "show");
    var main = new Properties();
    main.setProperty("site.name", "Not for a script");

    assertThat(
            Words.in(Locale.UK, (base, _) -> base.equals(Words.SCRIPTS) ? scripts : main).scripts())
        .containsExactly(Map.entry("show", "show"), Map.entry("tag", "It's {act}"));
  }

  @Test
  void thePseudoLanguageMarksTheWordsOfAScriptAndKeepsItsSlots() {
    var scripts = new Properties();
    scripts.setProperty("rows", "Rows: {rows}");

    assertThat(
            Words.pseudo((base, _) -> base.equals(Words.SCRIPTS) ? scripts : new Properties())
                .scripts()
                .get("rows"))
        .isNotEqualTo("Rows: {rows}")
        .endsWith(" {rows}")
        .matches(marked -> marked.replace("\u0301", "").equals("Rows: {rows}"));
  }

  @Test
  void aMessageForAScriptHasNoPlural() {
    var scripts = new Properties();
    scripts.setProperty("rows", "{rows, plural, one {# row} other {# rows}}");

    assertThatThrownBy(() ->
            Words.in(
                    Locale.UK, (base, _) -> base.equals(Words.SCRIPTS) ? scripts : new Properties())
                .scripts())
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("rows");
  }

  @Test
  void theScriptsOfThePagesGetTheirWordsFromTheBundle() {
    var technicalDiagram = "Technical diagram";
    assertThat(Words.in(Locale.UK).scripts())
        .containsEntry("image.techDesign", technicalDiagram)
        .containsEntry("image", "[image]");
    assertThat(Words.pseudo().scripts().get("image.techDesign"))
        .isNotEqualTo(technicalDiagram)
        .matches(marked -> marked.replace("\u0301", "").equals(technicalDiagram));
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
    var translations = Map.of("en", MESSAGES, "nl", DUTCH_MESSAGES);
    return Words.in(
        language,
        (base, name) ->
            base.equals(Words.BUNDLE)
                ? translations.getOrDefault(name, new Properties())
                : new Properties());
  }

  private static String said(Message message) {
    return said(WORDS, message);
  }

  private static String said(Words words, Message message) {
    return WordsFixtures.say(words, message);
  }

  /** The translations of bundle {@code base}, by their language. */
  private static Map<String, Properties> bundles(String base) throws IOException {
    var prefix = base + "_";
    var bundles = new TreeMap<String, Properties>();
    Arrays.stream(
            new PathMatchingResourcePatternResolver()
                .getResources("classpath*:" + prefix + "*.properties"))
        .map(Resource::getFilename)
        .map(name -> name.substring(prefix.length(), name.length() - ".properties".length()))
        .forEach(language -> bundles.put(language, Words.bundle(base, language)));
    return bundles;
  }
}
