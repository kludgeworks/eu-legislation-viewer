// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue;

import dev.kludgeworks.eulaw.language.Language;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

/**
 * The address of the page of an act. It names the act, the language, and the text of the act that
 * the page shows. There are three forms, and no address has a day:
 *
 * <ul>
 *   <li>{@code /eli/{eli}/{language}} is the text after the last amending act.
 *   <li>{@code /eli/{eli}/{language}/adopted} is the act as adopted.
 *   <li>{@code /eli/{eli}/{language}/after/{celex}} is the text after the amending act with that
 *       CELEX number.
 * </ul>
 *
 * <p>The ELI is the path of {@link Eli}. The language is the code of {@link Language}, in lower
 * case. The query has two optional parameters: {@code with}, the CELEX number of the amending act
 * that the text is compared with, and {@code changes=hidden}, the text without the changes. {@link
 * #path()} has no query, and {@link #href()} has it.
 *
 * @param with the amending act that the text is compared with, or null if there is none
 * @param changesHidden whether the page shows the text without the changes
 */
@ValueObject
public record ActAddress(
    Eli eli, Language language, Text text, @Nullable ActIdentifier with, boolean changesHidden) {

  private static final String ROOT = "eli";

  /** The pattern of the path of every address. */
  public static final String PATHS = "/" + ROOT + "/**";

  private static final String ADOPTED = "adopted";
  private static final String AFTER = "after";

  /** The parameter with the amending act that the text is compared with. */
  public static final String WITH = "with";

  /** The parameter that shows the text without the changes, and its one value. */
  public static final String CHANGES = "changes";

  public static final String HIDDEN = "hidden";

  /** The segment of an ELI before the day of a corrigendum. */
  public static final String CORRIGENDUM = "corrigendum";

  private static final Pattern DAY = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

  /** The text of an act that a page shows. */
  public sealed interface Text {

    /** The text after the last amending act. */
    @ValueObject
    record Last() implements Text {}

    /** The act as adopted. */
    @ValueObject
    record Adopted() implements Text {}

    /** The text after one amending act. */
    @ValueObject
    record After(ActIdentifier amendment) implements Text {}
  }

  /**
   * Returns the address of the text after the last amending act, with no compared act and with the
   * changes.
   */
  public static ActAddress last(Eli eli, Language language) {
    return new ActAddress(eli, language, new Text.Last(), null, false);
  }

  /** Returns the address of the act as adopted, with no compared act. */
  public ActAddress adopted() {
    return new ActAddress(eli, language, new Text.Adopted(), null, changesHidden);
  }

  /** Returns the address of the text after {@code amendment}, with no compared act. */
  public ActAddress after(ActIdentifier amendment) {
    return new ActAddress(eli, language, new Text.After(amendment), null, changesHidden);
  }

  /** Returns the same address, compared with {@code amendment}, or with no compared act if null. */
  public ActAddress comparedWith(@Nullable ActIdentifier amendment) {
    return new ActAddress(eli, language, text, amendment, changesHidden);
  }

  /** Returns the same address, with the changes if {@code shown}, or without them. */
  public ActAddress withChanges(boolean shown) {
    return new ActAddress(eli, language, text, with, !shown);
  }

  /** Returns the same address in {@code language}. */
  public ActAddress in(Language language) {
    return new ActAddress(eli, language, text, with, changesHidden);
  }

  /** Returns the path of the address, without the query. */
  public String path() {
    return Objects.requireNonNull(builder().build().encode().getPath());
  }

  /** Returns the path and, if the address has a compared act or hides the changes, the query. */
  public String href() {
    var builder = builder();
    if (with != null) {
      builder.queryParam(WITH, with.celex());
    }
    if (changesHidden) {
      builder.queryParam(CHANGES, HIDDEN);
    }
    return builder.build().encode().toUriString();
  }

  private UriComponentsBuilder builder() {
    var segments = new ArrayList<String>();
    segments.add(ROOT);
    segments.addAll(Arrays.asList(eli.path().split("/")));
    segments.add(language.code().toLowerCase(Locale.ROOT));
    switch (text) {
      case Text.Last _ -> {}
      case Text.Adopted _ -> segments.add(ADOPTED);
      case Text.After after -> {
        segments.add(AFTER);
        segments.add(after.amendment().celex());
      }
    }
    return UriComponentsBuilder.newInstance().pathSegment(segments.toArray(String[]::new));
  }

  /**
   * Reads an address from the path of a request and the values of its query parameters {@code with}
   * and {@code changes}. A segment of the path can have percent encoding. A null value means that
   * the parameter is not there.
   *
   * <p>Returns empty if the path is none of the three forms, if the language code is not the code
   * of an official EU language, if a CELEX number is not valid, or if {@code changes} is not {@code
   * hidden}.
   */
  public static Optional<ActAddress> parse(
      String path, @Nullable String with, @Nullable String changes) {
    if (changes != null && !HIDDEN.equals(changes)) {
      return Optional.empty();
    }
    ActIdentifier compared = null;
    if (with != null) {
      if (!ActIdentifier.isCelex(with)) {
        return Optional.empty();
      }
      compared = new ActIdentifier(with);
    }
    var prefix = "/" + ROOT + "/";
    if (!path.startsWith(prefix)) {
      return Optional.empty();
    }
    List<String> segments;
    try {
      segments =
          Arrays.stream(path.substring(prefix.length()).split("/", -1))
              .map(segment -> UriUtils.decode(segment, StandardCharsets.UTF_8))
              .toList();
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
    var size = segments.size();
    Text text;
    int languageAt;
    if (size >= 3 && ADOPTED.equals(segments.get(size - 1))) {
      text = new Text.Adopted();
      languageAt = size - 2;
    } else if (size >= 4 && AFTER.equals(segments.get(size - 2))) {
      var celex = segments.get(size - 1);
      if (!ActIdentifier.isCelex(celex)) {
        return Optional.empty();
      }
      text = new Text.After(new ActIdentifier(celex));
      languageAt = size - 3;
    } else if (size >= 2) {
      text = new Text.Last();
      languageAt = size - 1;
    } else {
      return Optional.empty();
    }
    if (endsWithADay(segments.subList(0, languageAt))) {
      return Optional.empty();
    }
    try {
      var language = Language.ofCode(segments.get(languageAt));
      var eli = new Eli(String.join("/", segments.subList(0, languageAt)));
      return Optional.of(new ActAddress(eli, language, text, compared, changes != null));
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }

  /**
   * Returns whether the ELI ends with a day, as the address of a text on a day does. The day of a
   * corrigendum is part of its ELI.
   */
  private static boolean endsWithADay(List<String> eli) {
    var size = eli.size();
    return size > 0
        && DAY.matcher(eli.get(size - 1)).matches()
        && (size < 2 || !CORRIGENDUM.equals(eli.get(size - 2)));
  }
}
