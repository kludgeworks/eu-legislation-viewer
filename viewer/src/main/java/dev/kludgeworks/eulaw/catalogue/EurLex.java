// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue;

import dev.kludgeworks.eulaw.content.EIdName;
import dev.kludgeworks.eulaw.language.Language;
import java.net.URI;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * The addresses of documents on EUR-Lex, the official site of EU law. The public methods that give
 * them are on the documents: {@link Eli#eurLex}, {@link ActIdentifier#eurLex}, {@link
 * Version#eurLex} and {@link Act#eurLex}.
 */
final class EurLex {
  private static final String SITE = "https://eur-lex.europa.eu/";

  /**
   * The number of an article, then the number of its paragraph if it has one. For example, "2",
   * "79.5", "6(3)" or "2.2(f)". A letter after the number of the article, as in "10a", is not
   * matched: the id of such an article is not known.
   */
  private static final Pattern ARTICLE =
      Pattern.compile("(\\d+)(?:(?:\\.|\\()(\\d+)\\)?)?(?![\\da-zA-Z]).*");

  /** The number of an annex, for example "II" or "3". */
  private static final Pattern ANNEX = Pattern.compile("[0-9IVXLC]+");

  private EurLex() {}

  /**
   * Returns {@code page}, the address of an act on EUR-Lex, at {@code provision}. EUR-Lex makes the
   * page of an act from its Formex, and gives ids to its parts from the identifiers of the Formex:
   * "art_2" for Article 2, "079.005" for Article 79(5), "anx_I" for Annex I, and "anx_1" for the
   * only annex. The page of an act that has no Formex has no ids. The browser then opens the page
   * at its start, as without an id. Returns {@code page} where the number of the provision gives no
   * id.
   */
  static URI at(URI page, ActDate.Provision provision) {
    return fragment(provision).map(id -> URI.create(page + "#" + id)).orElse(page);
  }

  private static Optional<String> fragment(ActDate.Provision provision) {
    var number = provision.number();
    return switch (provision.type()) {
      case ARTICLE -> {
        if (number == null) {
          yield Optional.empty();
        }
        var matched = ARTICLE.matcher(number);
        if (!matched.matches()) {
          yield Optional.empty();
        }
        var article = Integer.parseInt(matched.group(1));
        var paragraph = matched.group(2);
        yield Optional.of(
            paragraph == null
                ? EIdName.ARTICLE.numbered(Integer.toString(article))
                : String.format(Locale.ROOT, "%03d.%03d", article, Integer.valueOf(paragraph)));
      }
      case ANNEX ->
          number == null
              ? Optional.of(EIdName.ANNEX.numbered("1"))
              : Optional.of(number).filter(ANNEX.asMatchPredicate()).map(EIdName.ANNEX::numbered);
    };
  }

  /**
   * Returns the address of the original text of the act {@code eli}, in {@code language}. Without a
   * language, EUR-Lex chooses one. For example, {@code
   * https://eur-lex.europa.eu/eli/reg_impl/2015/1998/oj/eng}.
   */
  static URI byEli(Eli eli, @Nullable Language language) {
    return URI.create(
        SITE
            + "eli/"
            + eli.path()
            + "/oj"
            + (language == null ? "" : "/" + language.code().toLowerCase(Locale.ROOT)));
  }

  /**
   * Returns the address of the document {@code celex} in {@code language}. The document can be an
   * act or a consolidated version. For example, {@code
   * https://eur-lex.europa.eu/legal-content/EN/TXT/?uri=CELEX:32015R1998}.
   */
  static URI byCelex(String celex, Language language) {
    return URI.create(
        SITE
            + "legal-content/"
            + language.iso().toUpperCase(Locale.ROOT)
            + "/TXT/?uri=CELEX:"
            + celex);
  }
}
