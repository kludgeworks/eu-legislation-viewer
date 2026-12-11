// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site;

import com.ibm.icu.text.DateFormat;
import com.ibm.icu.text.ListFormatter;
import com.ibm.icu.text.MessageFormat;
import com.ibm.icu.text.MessagePattern;
import com.ibm.icu.util.TimeZone;
import com.ibm.icu.util.ULocale;
import gg.jte.Content;
import gg.jte.html.HtmlTemplateOutput;
import gg.jte.html.OwaspHtmlTemplateOutput;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import org.jetbrains.annotations.PropertyKey;
import org.jspecify.annotations.Nullable;

/**
 * The words of the viewer in one language. It puts a {@link Message} into words. A template calls
 * {@link #say} where HTML goes, and {@link #text} where the value of an attribute goes.
 *
 * <p>The words are in the bundles {@code words.properties} and {@code words_{language}.properties},
 * in the syntax of ICU MessageFormat. English is the source: a message that a language does not
 * have shows in English.
 *
 * <p>The messages that the scripts of a page say are in {@code scripts.properties} and {@code
 * scripts_{language}.properties}, in the same syntax without plurals or select forms.
 *
 * <p>ICU gets each number, and thus chooses the plural form. It also gets the name of each constant
 * of an enum, and thus chooses a form. Each other argument goes in as a slot. The words between the
 * slots and the contents of the slots become typed parts. The HTML renderer uses jte to escape
 * their text.
 */
public final class Words {

  /** Resolved message content. The strings are ready for a renderer to escape. */
  public sealed interface Part permits Part.Said, Part.Data, Part.Coded, Part.Linked {
    /** Words from a bundle or produced by ICU, marked in the pseudo-language. */
    record Said(String text) implements Part {}

    /** Data from outside the bundle. */
    record Data(String text) implements Part {}

    /** Data displayed as code. */
    record Coded(String text) implements Part {}

    /** A link with its resolved label, hover title and resolved opening announcement. */
    record Linked(String href, List<Part> label, @Nullable String title, @Nullable List<Part> opens)
        implements Part {
      public Linked {
        label = List.copyOf(label);
        if (opens != null) {
          opens = List.copyOf(opens);
        }
      }

      /** Returns whether the link leaves the viewer. */
      public boolean external() {
        return opens != null;
      }
    }
  }

  /** The language of the words where the reader has no other: British English. */
  public static final Locale SOURCE = Locale.UK;

  /**
   * The tag of the language that does not exist: English with a mark on each letter. On a page in
   * this language, a word without marks is a word that no bundle holds.
   */
  public static final String PSEUDO = "en-XA";

  /** The resource bundle of the viewer's messages ({@code words.properties}). */
  public static final String BUNDLE = "words";

  /** The resource bundle of the messages that page scripts say ({@code scripts.properties}). */
  public static final String SCRIPTS = "scripts";

  /** The languages that the frame of a page can have. */
  private static final List<Locale> LANGUAGES = List.of(SOURCE);

  private static final char OPEN = '';
  private static final char CLOSE = '';
  private static final char MARK = '́';
  private static final Map<String, Properties> BUNDLES = new ConcurrentHashMap<>();

  private final Locale language;
  private final boolean pseudo;

  /** Gives a bundle by its base name and language: its messages by their keys. */
  private final BiFunction<String, String, Properties> bundles;

  private Words(Locale language, boolean pseudo, BiFunction<String, String, Properties> bundles) {
    this.language = language;
    this.pseudo = pseudo;
    this.bundles = bundles;
  }

  /** Returns the words in {@code language}. */
  public static Words in(Locale language) {
    return new Words(language, false, Words::bundle);
  }

  /** Returns the words in {@code language}, from the bundles that {@code bundles} gives. */
  static Words in(Locale language, BiFunction<String, String, Properties> bundles) {
    return new Words(language, false, bundles);
  }

  /** Returns the words in the language that does not exist ({@link #PSEUDO}). */
  public static Words pseudo() {
    return new Words(SOURCE, true, Words::bundle);
  }

  /**
   * Returns the words for a reader.
   *
   * @param chosen the tag of the language that the reader chose, or null
   * @param accepted the languages that the browser of the reader asks for, the first one first
   * @return the words in the language that the reader chose, if the frame has it. If not, in the
   *     first language of the browser that the frame has. If it has none of them, in {@link
   *     #SOURCE}.
   */
  public static Words of(@Nullable String chosen, List<Locale> accepted) {
    if (PSEUDO.equals(chosen)) {
      return pseudo();
    }
    var asked = new ArrayList<Locale.LanguageRange>();
    if (chosen != null && !chosen.isBlank()) {
      asked.add(new Locale.LanguageRange(Locale.forLanguageTag(chosen).toLanguageTag()));
    }
    accepted.stream()
        .map(Locale::toLanguageTag)
        .filter(tag -> !tag.equals("und"))
        .forEach(tag -> asked.add(new Locale.LanguageRange(tag)));
    var found = asked.isEmpty() ? null : Locale.lookup(asked, LANGUAGES);
    return in(found == null ? SOURCE : found);
  }

  /** Returns the tag of the language of these words, for the {@code lang} attribute. */
  public String language() {
    return pseudo ? PSEUDO : language.toLanguageTag();
  }

  /** Returns the message {@code key} in words, as HTML. */
  public Content say(@PropertyKey(resourceBundle = BUNDLE) String key) {
    return say(Message.of(key));
  }

  /** Returns {@code message} in words, as HTML. */
  public Content say(Message message) {
    return out ->
        write(
            parts(message),
            out instanceof HtmlTemplateOutput html ? html : new OwaspHtmlTemplateOutput(out));
  }

  /** Returns the message as resolved parts in display order. */
  public List<Part> parts(Message message) {
    return parts(message, language);
  }

  private List<Part> parts(Message message, Locale inherited) {
    var slots = new ArrayList<Slot>();
    var said = format(message, inherited, slots);
    var parts = new ArrayList<Part>();
    var at = 0;
    while (at < said.length()) {
      var open = said.indexOf(OPEN, at);
      if (open < 0) {
        break;
      }
      if (open > at) {
        parts.add(new Part.Said(mark(said.substring(at, open))));
      }
      var close = said.indexOf(CLOSE, open);
      parts.add(
          switch (slots.get(Integer.parseInt(said.substring(open + 1, close)))) {
            case Slot.Data(String value) -> new Part.Data(value);
            case Slot.Coded(String value) -> new Part.Coded(value);
            case Slot.Made(String words) -> new Part.Said(mark(words));
            case Slot.Linked(Link link, Locale inLanguage) -> resolve(link, inLanguage);
          });
      at = close + 1;
    }
    if (at < said.length()) {
      parts.add(new Part.Said(mark(said.substring(at))));
    }
    return List.copyOf(parts);
  }

  private Part.Linked resolve(Link link, Locale inLanguage) {
    var says = link.says();
    var label =
        says == null
            ? List.<Part>of(new Part.Data(Objects.requireNonNull(link.data())))
            : parts(says, inLanguage);
    var opens = link.opens();
    return new Part.Linked(
        link.href(), label, link.title(), opens == null ? null : parts(opens, inLanguage));
  }

  /** Returns the message {@code key} in words, as text for an attribute. */
  public String text(@PropertyKey(resourceBundle = BUNDLE) String key) {
    return text(Message.of(key));
  }

  /**
   * Returns {@code message} in words, as text for an attribute. The template escapes it.
   *
   * @throws IllegalArgumentException if the message has a link
   */
  public String text(Message message) {
    var slots = new ArrayList<Slot>();
    var said = format(message, language, slots);
    var out = new StringBuilder();
    var at = 0;
    while (at < said.length()) {
      var open = said.indexOf(OPEN, at);
      if (open < 0) {
        break;
      }
      out.append(mark(said.substring(at, open)));
      var close = said.indexOf(CLOSE, open);
      switch (slots.get(Integer.parseInt(said.substring(open + 1, close)))) {
        case Slot.Data(String value) -> out.append(value);
        case Slot.Coded(String value) -> out.append(value);
        case Slot.Made(String words) -> out.append(mark(words));
        case Slot.Linked _ ->
            throw new IllegalArgumentException(
                "A message for an attribute has a link: " + message.key());
      }
      at = close + 1;
    }
    return out.append(mark(said.substring(at))).toString();
  }

  /**
   * Returns the messages that the scripts of a page say ({@code scripts.properties}), each by its
   * key. A script has no ICU: it puts a value in the place of each {@code {name}}. Thus each
   * message is given without the quotes of the ICU syntax.
   *
   * @throws IllegalArgumentException if a message has an argument that is not of the form {@code
   *     {name}}, for example a plural
   */
  public SortedMap<String, String> scripts() {
    var said = new TreeMap<String, String>();
    for (var key : bundles.apply(SCRIPTS, SOURCE.getLanguage()).stringPropertyNames()) {
      said.put(key, simple(key, pattern(SCRIPTS, key, language)));
    }
    return said;
  }

  /** Returns {@code pattern} as a script reads it: its text, and {@code {name}} for each slot. */
  private String simple(String key, String pattern) {
    var parsed = new MessagePattern(pattern);
    var out = new StringBuilder();
    var at = 0;
    for (var i = 0; i < parsed.countParts(); i++) {
      var part = parsed.getPart(i);
      out.append(mark(pattern.substring(at, part.getIndex())));
      switch (part.getType()) {
        case ARG_START -> {
          if (part.getArgType() != MessagePattern.ArgType.NONE) {
            throw new IllegalArgumentException(
                "A message for a script has an argument that is not {name}: " + key);
          }
        }
        case ARG_NAME, ARG_NUMBER -> out.append('{').append(parsed.getSubstring(part)).append('}');
        default -> {}
      }
      at = part.getLimit();
    }
    return out.toString();
  }

  /** What goes in the place of an argument that ICU does not format. */
  private sealed interface Slot {
    /** A string of data. It gets no mark of the pseudo-language. */
    record Data(String value) implements Slot {}

    /** A string of data that shows as code. */
    record Coded(String value) implements Slot {}

    /** Words that ICU made, for example a day with the name of its month. */
    record Made(String words) implements Slot {}

    /** A link, and the language of what it says. */
    record Linked(Link link, Locale language) implements Slot {}
  }

  private String format(Message message, Locale inherited, List<Slot> slots) {
    var language = message.language() == null ? inherited : message.language();
    var arguments = new HashMap<String, Object>();
    message
        .arguments()
        .forEach((name, value) -> arguments.put(name, argument(value, language, slots)));
    return new MessageFormat(pattern(BUNDLE, message.key(), language), ULocale.forLocale(language))
        .format(arguments);
  }

  private Object argument(Object value, Locale language, List<Slot> slots) {
    return switch (value) {
      case Number number -> number;
      case LocalDate date -> slot(slots, new Slot.Made(day(date, language, "dMMMMy")));
      case ShortDay date -> slot(slots, new Slot.Made(day(date.day(), language, "dMMMy")));
      case Enum<?> choice -> choice.name().toLowerCase(Locale.ROOT);
      case Locale named ->
          slot(
              slots,
              new Slot.Made(
                  ULocale.forLocale(named).getDisplayLanguage(ULocale.forLocale(language))));
      case String data -> slot(slots, new Slot.Data(data));
      case Code code -> slot(slots, new Slot.Coded(code.data()));
      case Message nested -> format(nested, language, slots);
      case Link link -> slot(slots, new Slot.Linked(link, language));
      case List<?> items ->
          ListFormatter.getInstance(ULocale.forLocale(language))
              .format(items.stream().map(item -> argument(item, language, slots)).toList());
      case Alternatives(List<?> items) ->
          ListFormatter.getInstance(
                  ULocale.forLocale(language), ListFormatter.Type.OR, ListFormatter.Width.WIDE)
              .format(items.stream().map(item -> argument(item, language, slots)).toList());
      default ->
          throw new IllegalArgumentException(
              "A message cannot show a " + value.getClass().getName());
    };
  }

  private static String slot(List<Slot> slots, Slot slot) {
    slots.add(slot);
    return String.valueOf(OPEN) + (slots.size() - 1) + CLOSE;
  }

  private static void write(List<Part> parts, HtmlTemplateOutput out) {
    for (var part : parts) {
      switch (part) {
        case Part.Said(String text) -> out.writeUserContent(text);
        case Part.Data(String text) -> out.writeUserContent(text);
        case Part.Coded(String text) -> {
          out.writeContent("<code>");
          out.writeUserContent(text);
          out.writeContent("</code>");
        }
        case Part.Linked link -> write(link, out);
      }
    }
  }

  private static void write(Part.Linked link, HtmlTemplateOutput out) {
    out.writeContent("<a href=\"");
    out.setContext("a", "href");
    out.writeUserContent(link.href());
    var title = link.title();
    if (title != null) {
      out.writeContent("\" title=\"");
      out.setContext("a", "title");
      out.writeUserContent(title);
    }
    out.setContext("a", null);
    out.writeContent(link.external() ? "\" rel=\"external\">" : "\">");
    write(link.label(), out);
    var opens = link.opens();
    if (opens != null) {
      out.writeContent("<span aria-hidden=\"true\"> ↗</span><span class=\"visually-hidden\"> ");
      write(opens, out);
      out.writeContent("</span>");
    }
    out.writeContent("</a>");
  }

  private String mark(String words) {
    if (!pseudo) {
      return words;
    }
    var out = new StringBuilder(words.length() * 2);
    words
        .codePoints()
        .forEach(letter -> {
          out.appendCodePoint(letter);
          if (Character.isLetter(letter)) {
            out.append(MARK);
          }
        });
    return out.toString();
  }

  private static String day(LocalDate date, Locale language, String skeleton) {
    var format = DateFormat.getInstanceForSkeleton(skeleton, ULocale.forLocale(language));
    format.setTimeZone(TimeZone.GMT_ZONE);
    return format.format(Date.from(date.atStartOfDay(ZoneOffset.UTC).toInstant()));
  }

  /** Returns the pattern of {@code key} in {@code language}, or in English if it has none. */
  private String pattern(String base, String key, Locale language) {
    var own = bundles.apply(base, language.getLanguage()).getProperty(key);
    if (own != null) {
      return own;
    }
    var source = bundles.apply(base, SOURCE.getLanguage()).getProperty(key);
    if (source == null) {
      throw new IllegalArgumentException("No message " + key + " in " + base);
    }
    return source;
  }

  /**
   * Returns {@code key}. The {@link PropertyKey} annotation lets an IDE check that the key is in
   * {@code scripts.properties}. No step of the build checks it.
   */
  public static @PropertyKey(resourceBundle = SCRIPTS) String scriptKey(
      @PropertyKey(resourceBundle = SCRIPTS) String key) {
    return key;
  }

  /**
   * Returns the bundle {@code base} in {@code language}: its messages by their keys. Empty if it
   * has none.
   */
  static Properties bundle(String base, String language) {
    return BUNDLES.computeIfAbsent(
        base + ':' + language,
        _ -> {
          var resource =
              language.equals(SOURCE.getLanguage())
                  ? "/" + base + ".properties"
                  : "/" + base + "_" + language + ".properties";
          var bundle = new Properties();
          try (var in = Words.class.getResourceAsStream(resource)) {
            if (in != null) {
              try (var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                bundle.load(reader);
              }
            }
          } catch (IOException e) {
            throw new UncheckedIOException(e);
          }
          return bundle;
        });
  }
}
