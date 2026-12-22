// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActOverTime;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * The head of the page of an act: the title of the act, its ELI and its CELEX, each a link to
 * EUR-Lex, the language switch and the mode switch.
 *
 * <p>The title is in the language of the page if Cellar has it, else in English, else it is the
 * CELEX of the act.
 *
 * @param title the title of the act. In English, the title stops at its date.
 * @param subject the rest of the English title. Null in other languages.
 * @param titleLanguage the language of the title, as the HTML {@code lang} attribute has it. Null
 *     when the title is a CELEX.
 * @param eli the ELI of the act, as EUR-Lex writes it
 * @param eliHref its address on EUR-Lex, by its ELI
 * @param celex the CELEX of the act
 * @param celexHref its address on EUR-Lex, by its CELEX, in the language of the page
 * @param language the language of the page, by its own name
 * @param languages the 24 official languages, in the EU's order. A language is greyed where a
 *     version on the page is not in it.
 * @param history the address of the history of the act. Null when the page is the history.
 * @param historyLabel the label of the link to the history, with the number of amending acts
 * @param historyEmpty whether the act has no amending act and no corrigendum in the language. Then
 *     the label is not a link.
 * @param read the address of the page of the version. Null when the reader reads.
 * @param preparing whether the act is being prepared. Then the mode switch is not a link yet.
 * @param notices the address of the stream of notices that the act changed ({@code
 *     NoticeController}). Null while the act is being prepared.
 */
public record MastheadView(
    String title,
    @Nullable String subject,
    @Nullable String titleLanguage,
    String eli,
    String eliHref,
    String celex,
    String celexHref,
    String language,
    List<Choice> languages,
    @Nullable String history,
    Message historyLabel,
    boolean historyEmpty,
    @Nullable String read,
    boolean preparing,
    @Nullable String notices) {

  public MastheadView {
    languages = List.copyOf(languages);
  }

  /**
   * Returns the head of the page of {@code version} of {@code act}, in {@code language}. The reader
   * asked for the version on the date {@code asked}. The language switch keeps that date.
   */
  public static MastheadView reading(ActOverTime overTime, Version version, LocalDate asked) {
    var act = overTime.act();
    var language = overTime.language();
    var eli = eli(act);
    return of(
        overTime,
        each -> Links.read(eli, asked, each),
        each -> version.languages().contains(each) ? null : Message.of("mast.language.notThisText"),
        Links.history(eli, asked, language),
        null);
  }

  /**
   * Returns the head of the comparison of the law on {@code fromDay} with the law on {@code toDay},
   * for {@code act}, in {@code language}. The language switch keeps the two days, and the provision
   * {@code occurrence} if the page is limited to one. It greys each language that the act has no
   * text in on a day. Read reads the law on {@code toDay}.
   *
   * @param textFrom the languages that the versions of {@code fromDay} have
   * @param textTo the languages that the versions of {@code toDay} have
   */
  public static MastheadView comparing(
      ActOverTime overTime,
      LocalDate fromDay,
      LocalDate toDay,
      @Nullable String occurrence,
      Set<Language> textFrom,
      Set<Language> textTo) {
    var act = overTime.act();
    var language = overTime.language();
    var eli = eli(act);
    return of(
        overTime,
        each -> {
          var page = new CompareAddress(Links.compare(eli, each), fromDay, toDay, null, null);
          return occurrence == null ? page.href() : page.href(occurrence);
        },
        each -> {
          var inFrom = textFrom.contains(each);
          var inTo = textTo.contains(each);
          if (inFrom && inTo) {
            return null;
          }
          var name = Locale.forLanguageTag(each.iso());
          return Message.of(
                  inFrom
                      ? "mast.language.noTextTo"
                      : inTo ? "mast.language.noTextFrom" : "mast.language.noText")
              .with("language", name);
        },
        Links.history(eli, toDay, language),
        Links.read(eli, toDay, language));
  }

  /**
   * Returns the head of the history of {@code act} on {@code day}, in {@code language}, and of the
   * page of one of its amending acts. The language switch keeps the day. Read reads the law on
   * {@code day}.
   */
  public static MastheadView history(ActOverTime overTime, LocalDate day) {
    var act = overTime.act();
    var language = overTime.language();
    var eli = eli(act);
    return of(
        overTime,
        each -> Links.history(eli, day, each),
        each -> null,
        null,
        Links.read(eli, day, language));
  }

  private static MastheadView of(
      ActOverTime overTime,
      Function<Language, String> page,
      Function<Language, @Nullable Message> missing,
      @Nullable String history,
      @Nullable String read) {
    var act = overTime.act();
    var language = overTime.language();
    var eli = eli(act);
    var titled = act.title(language).isPresent() ? language : Language.ENG;
    var full = act.title(titled).orElseGet(act.id()::celex);
    // Split English titles only, for now. The titles in other languages have their own patterns.
    var dated = Subject.DATED.matcher(full);
    var split = titled == Language.ENG && dated.matches();
    return new MastheadView(
        split ? dated.group(1) : full,
        split ? dated.group(2) : null,
        act.title(titled).isPresent() ? titled.iso() : null,
        "eli/" + eli.path() + "/oj",
        eli.eurLex().toString(),
        act.id().celex(),
        act.id().eurLex(language).toString(),
        language.endonym(),
        Language.inProtocolOrder().stream()
            .map(each -> {
              var why = missing.apply(each);
              return new Choice(
                  each.endonym(),
                  each.iso(),
                  why == null ? page.apply(each) : null,
                  each == language,
                  why);
            })
            .toList(),
        history,
        historyLabel(overTime),
        overTime.amendingActs().isEmpty() && overTime.corrigenda().isEmpty(),
        read,
        false,
        Links.notices(eli, language));
  }

  /**
   * Returns the label of the link to the history of {@code act}. The history lists the amending
   * acts, and below them the corrigenda. The label names the corrigenda only where they are all
   * that the history shows.
   */
  private static Message historyLabel(ActOverTime overTime) {
    var amending = overTime.amendingActs().size();
    var corrigenda = overTime.corrigenda().size();
    return amending == 0 && corrigenda > 0
        ? Message.of("mast.history.corrigenda")
            .with("amending", amending)
            .with("corrigenda", corrigenda)
        : Message.of("mast.history").with("amending", amending);
  }

  /**
   * Returns this head for the time while the act is being prepared. The mode switch is not a link
   * yet.
   */
  public MastheadView whilePreparing() {
    return new MastheadView(
        title,
        subject,
        titleLanguage,
        eli,
        eliHref,
        celex,
        celexHref,
        language,
        languages,
        history,
        historyLabel,
        historyEmpty,
        read,
        true,
        null);
  }

  private static Eli eli(Act act) {
    return Objects.requireNonNull(act.eli(), () -> act.id() + " has no ELI to link by");
  }

  /**
   * A language of the language switch.
   *
   * @param name the name of the language, in that language
   * @param iso the ISO 639-1 code of the language, as the HTML {@code lang} and {@code hreflang}
   *     attributes have it
   * @param href the address of the page in this language. Null where a version on the page is not
   *     in this language.
   * @param current whether this is the language of the page
   * @param missing why the language is greyed. For example, "Not for this version" or "From isn’t
   *     in Irish". Null where it is not greyed.
   */
  public record Choice(
      String name, String iso, @Nullable String href, boolean current, @Nullable Message missing) {}
}
