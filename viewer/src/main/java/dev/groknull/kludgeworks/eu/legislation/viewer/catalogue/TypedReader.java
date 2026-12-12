// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Typed.ByCelex;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Typed.ByConsolidatedText;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Typed.ByEli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Typed.Words;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

/** Reads what a reader typed to find an act ({@link Typed#read}). */
final class TypedReader {
  /** The host of the ELI addresses of the Publications Office. */
  private static final String ELI_HOST = "data.europa.eu";

  /** The host of EUR-Lex. */
  private static final String EUR_LEX_HOST = "eur-lex.europa.eu";

  /** The first segment of the path of an ELI address, and of the address of a page of an act. */
  private static final String ELI_ROOT = "eli";

  /** The segment of an ELI address after the ELI of an act, for its text in the Journal. */
  private static final String JOURNAL = "oj";

  /** The CELEX number of an act, in any sector but 0. For example, {@code 32022D0728(01)}. */
  private static final Pattern CELEX =
      Pattern.compile("[1-9]\\d{4}[A-Z]{1,2}\\d{3,}(?:\\(\\d{2}\\))?");

  /** The CELEX number of a consolidated text. For example, {@code 02015R1998-20260322}. */
  private static final Pattern CONSOLIDATED =
      Pattern.compile("0\\d{4}[A-Z]{1,2}\\d{3,}(?:\\(\\d{2}\\))?-\\d{8}");

  /** An ELI path: a type, a year and the rest. For example, {@code reg_impl/2015/1998}. */
  private static final Pattern ELI_PATH = Pattern.compile("[A-Za-z_]+/\\d{4}/\\S+");

  /** What precedes a CELEX number in the query of EUR-Lex and in a citation: {@code CELEX:}. */
  private static final Pattern CELEX_PREFIX = Pattern.compile("(?i)celex:");

  private TypedReader() {}

  /** Returns what {@code text} is ({@link Typed#read}). */
  static Optional<Typed> read(String text) {
    var typed = text.strip();
    if (typed.isEmpty()) {
      return Optional.empty();
    }
    return address(typed).or(() -> identifier(typed)).or(() -> Optional.of(new Words(typed)));
  }

  /** Returns what the address {@code typed} names, or empty if it is no address of an act. */
  private static Optional<Typed> address(String typed) {
    if (!typed.startsWith("/") && !typed.contains("://")) {
      return Optional.empty();
    }
    URI uri;
    try {
      uri = new URI(typed);
    } catch (URISyntaxException e) {
      return Optional.empty();
    }
    var path = uri.getRawPath() == null ? "" : uri.getRawPath();
    var host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
    if (host.equals(ELI_HOST) || host.equals(EUR_LEX_HOST)) {
      var eli = journalEli(path);
      if (eli.isPresent() || host.equals(ELI_HOST)) {
        return eli;
      }
      var query = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
      return query.getOrDefault("uri", List.of()).stream()
          .map(value -> UriUtils.decode(value, StandardCharsets.UTF_8))
          .flatMap(value -> celex(value).stream())
          .findFirst();
    }
    return ActAddress.parse(path, null, null).map(address -> new ByEli(address.eli()));
  }

  /**
   * Returns the ELI of an ELI address of the Journal: the segments after {@code /eli/} and before
   * {@code /oj}, if there is one. For example, {@code /eli/reg_impl/2015/1998/oj/eng} gives {@code
   * reg_impl/2015/1998}.
   */
  private static Optional<Typed> journalEli(String path) {
    var segments =
        Arrays.stream(path.split("/"))
            .filter(segment -> !segment.isEmpty())
            .map(segment -> UriUtils.decode(segment, StandardCharsets.UTF_8))
            .toList();
    if (segments.size() < 2 || !segments.getFirst().equals(ELI_ROOT)) {
      return Optional.empty();
    }
    var end = segments.indexOf(JOURNAL);
    var eli = segments.subList(1, end < 0 ? segments.size() : end);
    return eli(String.join("/", eli));
  }

  /** Returns the CELEX number or the ELI path that {@code typed} is, or empty. */
  private static Optional<Typed> identifier(String typed) {
    return celex(typed)
        .or(() ->
            ELI_PATH.matcher(typed).matches() ? eli(withoutJournal(typed)) : Optional.empty());
  }

  /** Returns the CELEX number that {@code typed} is, with or without {@code CELEX:}, or empty. */
  private static Optional<Typed> celex(String typed) {
    var number = CELEX_PREFIX.matcher(typed).replaceFirst("").strip().toUpperCase(Locale.ROOT);
    if (CELEX.matcher(number).matches()) {
      return Optional.of(new ByCelex(new ActIdentifier(number)));
    }
    if (CONSOLIDATED.matcher(number).matches()) {
      return Optional.of(new ByConsolidatedText(number));
    }
    return Optional.empty();
  }

  /** Returns the ELI path without {@code /oj} and what follows it. */
  private static String withoutJournal(String path) {
    var at = path.indexOf("/" + JOURNAL);
    var cut =
        at >= 0
            && (at + JOURNAL.length() + 1 == path.length()
                || path.charAt(at + JOURNAL.length() + 1) == '/');
    return cut ? path.substring(0, at) : path;
  }

  private static Optional<Typed> eli(String path) {
    try {
      return Optional.of(new ByEli(new Eli(path)));
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }
}
