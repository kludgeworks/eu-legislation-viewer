// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.plugin.core.PluginRegistry;

/**
 * Asks the rules about the citation of an act: how the Official Journal writes its number ({@link
 * TheNumberAsWritten}), and how it is cited. Asks also the rules about a citation that the reader
 * typed: which year each of its numbers can be ({@link AYearOfTwoDigits}), and which acts it names
 * ({@link ACitationGoesToOneAct}).
 */
@Service
public class Citations {

  private final PluginRegistry<TheNumberAsWritten, TheNumberAsWritten.Facts> written;
  private final PluginRegistry<AYearOfTwoDigits, String> years;
  private final ACitationGoesToOneAct goesToOneAct;

  Citations(
      List<TheNumberAsWritten> written,
      List<AYearOfTwoDigits> years,
      ACitationGoesToOneAct goesToOneAct) {
    this.written = PluginRegistry.of(written);
    this.years = PluginRegistry.of(years);
    this.goesToOneAct = goesToOneAct;
  }

  /**
   * Returns how the Official Journal writes the number of {@code act} ({@link TheNumberAsWritten}).
   *
   * @param act the act
   * @param title its English title, as the Official Journal gives it. Empty if there is none.
   * @return its number as written. Empty for an act that is not a regulation, a directive or a
   *     decision of sector 3, for example 32002F0584.
   */
  public Optional<WrittenNumber> written(ActIdentifier act, String title) {
    return act.numbered()
        .filter(numbered -> "RLD".indexOf(numbered.type()) >= 0)
        .map(numbered -> {
          var facts = new TheNumberAsWritten.Facts(numbered, title);
          return written.getRequiredPluginFor(facts).answer(facts);
        });
  }

  /**
   * Returns the number of {@code act} to show, without "No": its number as written ({@link
   * #written}), else the year of four digits and the number of its CELEX number. For example,
   * 2531/98 for Regulation (EC) No 2531/98, and 2002/584 for 32002F0584. Empty for an act whose
   * CELEX number gives no number, such as a corrigendum.
   *
   * @param act the act
   * @param title its English title, as the Official Journal gives it. Empty if there is none.
   */
  public Optional<String> number(ActIdentifier act, String title) {
    return written(act, title)
        .map(WrittenNumber::number)
        .or(() ->
            act.numbered()
                .map(each -> String.format(Locale.ROOT, "%04d/%d", each.year(), each.number())));
  }

  /**
   * Returns the {@link #number(ActIdentifier, String) number} of {@code each}, {@code act} or an
   * act that its versions integrate. The title is the English title of the publication of {@code
   * each}, else the English title of {@code act} if {@code each} is {@code act}.
   */
  public Optional<String> number(Act act, ActIdentifier each) {
    var title =
        act.publication(each)
            .flatMap(publication -> publication.title(Language.ENG))
            .or(() -> each.equals(act.id()) ? act.title(Language.ENG) : Optional.empty())
            .orElse("");
    return number(each, title);
  }

  /**
   * Returns how the Official Journal cites {@code act}:
   *
   * <ul>
   *   <li>A numbered act is cited by its number, without its title. For example, 2017/815.
   *   <li>A corrigendum is cited by its number and the act. For example, "Corrigendum 1 to
   *       2019/103".
   *   <li>Anything else is cited by its CELEX.
   * </ul>
   */
  public String cited(ActIdentifier act) {
    return act.corrected()
        .map(corrected ->
            "Corrigendum " + act.corrigendumNumber().orElseThrow() + " to " + cited(corrected))
        .orElseGet(() -> number(act, "").orElseGet(act::celex));
  }

  /**
   * Returns how {@code each}, {@code act} or an act that its versions integrate, is cited, as
   * {@link #cited(ActIdentifier)}. Since 2015 EU acts share one numbering, so the number alone is
   * clear. An older act also needs its kind, in short form, which its English title gives. For
   * example, "Reg. (EC) 272/2009" for Regulation (EC) No 272/2009, or "Dir. 2010/18/EU". Cellar's
   * titles may have a no-break space after "No". If the catalogue has no such title, it is the
   * number alone.
   */
  public String cited(Act act, ActIdentifier each) {
    var plain = each.corrigendum() ? cited(each) : number(act, each).orElseGet(() -> cited(each));
    if (each.corrigendum() || each.numberedAlone()) {
      return plain;
    }
    var title = act.publication(each).flatMap(publication -> publication.title(Language.ENG));
    if (title.isEmpty()) {
      return plain;
    }
    var regulation =
        Pattern.compile(
                "Regulation\\s+\\(([^)]+)\\)\\s+No\\s+" + Pattern.quote(plain) + "\\b",
                Pattern.UNICODE_CHARACTER_CLASS)
            .matcher(title.orElseThrow());
    if (regulation.find()) {
      return "Reg. (" + regulation.group(1) + ") " + plain;
    }
    var other =
        Pattern.compile(
                "(Directive|Decision)\\s+(?:No\\s+)?"
                    + Pattern.quote(plain)
                    + "/([A-Za-z]+(?:,\\s?[A-Za-z]+)?)",
                Pattern.UNICODE_CHARACTER_CLASS)
            .matcher(title.orElseThrow());
    if (other.find()) {
      return (other.group(1).equals("Directive") ? "Dir. " : "Dec. ")
          + plain
          + "/"
          + other.group(2);
    }
    return plain;
  }

  /**
   * Returns how {@code each} is cited and where it was published. {@code each} is {@code base}, an
   * act that amends it, or an act that its versions integrate. The title is in {@code language} if
   * Cellar has it in that language. If not, it is in English.
   */
  public History.Reference reference(Act base, ActIdentifier each, Language language) {
    var publication = base.publication(each);
    var titled =
        publication.flatMap(found -> found.title(language)).isPresent() ? language : Language.ENG;
    return new History.Reference(
        each,
        cited(base, each),
        publication
            .flatMap(found -> found.title(titled))
            .map(text -> new History.Title(text, titled))
            .orElse(null),
        publication.map(Publication::journal).orElse(null),
        base.eurLex(each, language));
  }

  /**
   * Returns how {@code act} cites each act that it names, in {@code language}: the act itself, each
   * act that its versions integrate or that amends or repeals it, each act that Cellar has a
   * publication of for it, and {@code more}.
   */
  public CitedActs of(Act act, Language language, Collection<ActIdentifier> more) {
    var acts = new LinkedHashSet<ActIdentifier>();
    acts.add(act.id());
    acts.addAll(act.publications().keySet());
    act.amendments().forEach(each -> acts.add(each.act()));
    acts.addAll(act.repealedBy());
    act.timeline().versions().forEach(version -> acts.addAll(version.integrates()));
    acts.addAll(more);
    var references = new HashMap<ActIdentifier, History.Reference>();
    var plain = new HashMap<ActIdentifier, String>();
    for (var each : acts) {
      references.put(each, reference(act, each, language));
      plain.put(each, cited(each));
    }
    return new CitedActs(references, plain);
  }

  /**
   * Returns the year that a number of a citation can be.
   *
   * @param typed the number, as the reader typed it
   * @return the year. Empty if the number can be no year.
   */
  public OptionalInt year(String typed) {
    return years.getRequiredPluginFor(typed).answer(typed);
  }

  /**
   * Returns the years and numbers that the acts of {@code citation} can have: its first number as
   * the year, then its second number as the year. A number that can be no year gives no pair.
   */
  public List<YearAndNumber> yearsAndNumbers(Citation citation) {
    var pairs = new ArrayList<YearAndNumber>();
    year(citation.first())
        .ifPresent(year -> pairs.add(new YearAndNumber(year, Integer.parseInt(citation.second()))));
    year(citation.second())
        .ifPresent(year -> pairs.add(new YearAndNumber(year, Integer.parseInt(citation.first()))));
    return List.copyOf(pairs);
  }

  /**
   * Returns the acts that {@code citation} names, in order. The search goes to the first act.
   *
   * @param citation the citation that the reader typed
   * @param candidates the acts whose year and number are the two numbers of the citation
   */
  public List<ActIdentifier> named(Citation citation, List<Citation.Candidate> candidates) {
    return goesToOneAct.answer(new ACitationGoesToOneAct.Facts(citation, candidates));
  }

  /** A year and a natural number that an act can have. */
  public record YearAndNumber(int year, int number) {}
}
