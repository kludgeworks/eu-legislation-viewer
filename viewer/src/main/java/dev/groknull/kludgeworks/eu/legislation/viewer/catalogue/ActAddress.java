// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

/**
 * The address of the page of an act. It names the act, the language, and which text of the act the
 * page shows. There are three forms, and no address has a day:
 *
 * <ul>
 *   <li>{@code /eli/{eli}/{language}} is the text after the last amending act. For example, {@code
 *       /eli/reg_impl/2015/1998/eng}.
 *   <li>{@code /eli/{eli}/{language}/adopted} is the act as adopted. For example, {@code
 *       /eli/reg_impl/2015/1998/eng/adopted}.
 *   <li>{@code /eli/{eli}/{language}/after/{celex}} is the text after the amending act with that
 *       CELEX number. For example, {@code /eli/reg_impl/2015/1998/eng/after/32026R0449} is
 *       Implementing Regulation 2015/1998 after Implementing Regulation 2026/449.
 * </ul>
 *
 * <p>The ELI is the path of {@link Eli}. The language is the code of {@link Language}, in lower
 * case. The query of an address has two optional parameters. The query is not part of {@link
 * #path()}, and {@link #href()} has it.
 *
 * <ul>
 *   <li>{@code with}: the amending act that the text is compared with, for example {@code
 *       /eli/reg_impl/2015/1998/eng/after/32026R0449?with=32021R0255}.
 *   <li>{@code changes=hidden}: the page shows the text as it reads, without the changes, for
 *       example {@code /eli/reg_impl/2015/1998/eng/after/32026R0449?changes=hidden}.
 * </ul>
 *
 * @param eli the ELI of the act
 * @param language the language of the text
 * @param text which text of the act the page shows
 * @param with the amending act that the text is compared with, or null if there is none
 * @param changesHidden whether the page shows the text without the changes
 */
@ValueObject
public record ActAddress(
    Eli eli, Language language, Text text, @Nullable ActIdentifier with, boolean changesHidden) {

  private static final String ROOT = "eli";
  private static final String ADOPTED = "adopted";
  private static final String AFTER = "after";
  private static final String WITH = "with";
  private static final String CHANGES = "changes";
  private static final String HIDDEN = "hidden";

  /** Which text of an act a page shows. */
  public sealed interface Text {

    /** The text after the last amending act. */
    record Last() implements Text {}

    /** The act as adopted. */
    record Adopted() implements Text {}

    /**
     * The text after one amending act.
     *
     * @param amendment the amending act
     */
    record After(ActIdentifier amendment) implements Text {}
  }

  /**
   * Returns the address of the text after the last amending act of the act, in {@code language},
   * with no compared act and with the changes. For example, {@code /eli/reg/2008/767/deu}.
   */
  public static ActAddress last(Eli eli, Language language) {
    return new ActAddress(eli, language, new Text.Last(), null, false);
  }

  /**
   * Returns the address of the act as adopted, in the same language, with no compared act. The
   * changes show or not, as they do at this address. For example, {@code
   * /eli/reg/2016/679/eng/adopted}.
   */
  public ActAddress adopted() {
    return new ActAddress(eli, language, new Text.Adopted(), null, changesHidden);
  }

  /**
   * Returns the address of the text after {@code amendment}, in the same language, with no compared
   * act. The changes show or not, as they do at this address. For example, {@code
   * /eli/reg_impl/2015/1998/eng/after/32026R0449} for the text after Implementing Regulation
   * 2026/449.
   */
  public ActAddress after(ActIdentifier amendment) {
    return new ActAddress(eli, language, new Text.After(amendment), null, changesHidden);
  }

  /**
   * Returns the same address with {@code amendment} as the act that the text is compared with. If
   * {@code amendment} is null, the address has no compared act.
   */
  public ActAddress comparedWith(@Nullable ActIdentifier amendment) {
    return new ActAddress(eli, language, text, amendment, changesHidden);
  }

  /**
   * Returns the same address, with the changes if {@code shown}, or without them. For example,
   * {@code /eli/reg_impl/2015/1998/eng/after/32026R0449} becomes {@code
   * /eli/reg_impl/2015/1998/eng/after/32026R0449?changes=hidden} without them.
   */
  public ActAddress withChanges(boolean shown) {
    return new ActAddress(eli, language, text, with, !shown);
  }

  /**
   * Returns the same address in {@code language}. For example, {@code
   * /eli/reg_impl/2015/1998/eng/after/32026R0449} becomes {@code
   * /eli/reg_impl/2015/1998/fra/after/32026R0449}.
   */
  public ActAddress in(Language language) {
    return new ActAddress(eli, language, text, with, changesHidden);
  }

  /**
   * Returns the path of the address, without the query. For example, {@code
   * /eli/reg_impl/2015/1998/eng/after/32026R0449}. It has no day.
   */
  public String path() {
    return Objects.requireNonNull(builder().build().encode().getPath());
  }

  /**
   * Returns the path and, if the address has a compared act or hides the changes, the query. For
   * example, {@code /eli/reg_impl/2015/1998/eng/after/32026R0449?with=32021R0255}. Without either,
   * it is the same as {@link #path()}.
   */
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
      case Text.Last last -> {}
      case Text.Adopted adopted -> segments.add(ADOPTED);
      case Text.After after -> {
        segments.add(AFTER);
        segments.add(after.amendment().celex());
      }
    }
    return UriComponentsBuilder.newInstance().pathSegment(segments.toArray(String[]::new));
  }

  /**
   * Reads an address from the path of a request and the values of its query parameters {@code with}
   * and {@code changes}. The path starts with {@code /eli/} and is one of the three forms. The
   * language is the last segment of the first form, the one before {@code adopted} in the second,
   * and the one before {@code after} in the third. A segment can have percent encoding.
   *
   * <p>Returns empty if the path is none of the three forms, if the language code is not one of an
   * official EU language, if the end of the third form is not a CELEX number, if {@code with} is
   * not a CELEX number, or if {@code changes} is not {@code hidden}. A null value means that the
   * parameter is not there.
   *
   * @param path the path of the request, for example {@code
   *     /eli/reg_impl/2015/1998/eng/after/32026R0449}
   * @param with the value of the query parameter {@code with}, or null
   * @param changes the value of the query parameter {@code changes}, or null
   */
  public static Optional<ActAddress> parse(
      String path, @Nullable String with, @Nullable String changes) {
    if (changes != null && !changes.equals(HIDDEN)) {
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
    if (size >= 3 && segments.get(size - 1).equals(ADOPTED)) {
      text = new Text.Adopted();
      languageAt = size - 2;
    } else if (size >= 4 && segments.get(size - 2).equals(AFTER)) {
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
    try {
      var language = Language.ofCode(segments.get(languageAt));
      var eli = new Eli(String.join("/", segments.subList(0, languageAt)));
      return Optional.of(new ActAddress(eli, language, text, compared, changes != null));
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }
}
