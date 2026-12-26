// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment.Role;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Places.APageNamesAPlaceAsEurLexDoes;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.SparqlResult;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Reads the amendments of an act from the answer to {@code amendments.rq}. For each amended
 * location it reads its place in words, as EUR-Lex names it ({@link APageNamesAPlaceAsEurLexDoes}),
 * the role, the days and the languages that the amendment is limited to. The role is a code from
 * the authority table {@code fd_375}. It keeps a role it does not know as {@code OTHER} ({@link
 * AnUnknownTypeChangesNoWords}) and logs a warning. Cellar writes a day in two forms ({@link
 * CellarDates.APlaceholderIsNoDay}). A placeholder for a day becomes no day. A value that is not a
 * day becomes no day, and it logs a warning.
 */
@Component
final class CellarAmendments {
  private static final Logger LOG = LoggerFactory.getLogger(CellarAmendments.class);

  /**
   * An authority code as Cellar writes it in an annotation. For example, {@code
   * {R|http://…/fd_375/R}}.
   */
  private static final Pattern CODE = Pattern.compile("\\{([^|}]*)\\|[^}]*}");

  /**
   * The answer is the {@link Role} of the type. {@link Role#wording()} tells if a role changes the
   * words. Cellar's type {@code TXT} is {@link Role#AMENDMENT}, and so is an amendment with no type
   * at a location with {@code DEVIENT}. Each other type that is not a role is {@link Role#OTHER}.
   *
   * {@snippet
   *  lang="properties" file="catalogue/the-history-of-an-act.feature" region="an-unknown-type-changes-no-words"
   * }
   *
   * @param code the type as Cellar writes it, for example {@code R} or {@code TXT}. Empty if Cellar
   *     gives no type.
   * @param location the location as Cellar writes it
   */
  record AnUnknownTypeChangesNoWords(String code, String location) implements Rule<Role> {

    /** The word with which Cellar writes a renumbering in a location. */
    private static final String RENUMBERED = "DEVIENT";

    @Override
    public Role answer() {
      return Role.of(code)
          .orElseGet(() ->
              "TXT".equals(code) || code.isEmpty() && location.contains(RENUMBERED)
                  ? Role.AMENDMENT
                  : Role.OTHER);
    }
  }

  /**
   * Returns the amendments in the answer, in the order of the answer. It leaves out amendments by a
   * subject that is not an act.
   */
  List<Amendment> of(ActIdentifier base, SparqlResult answer) {
    var amendments = new ArrayList<Amendment>();
    var unknown = new TreeSet<String>();
    var notDays = new TreeSet<String>();
    for (var row : answer.rows()) {
      var subject = row.get("subject");
      if (!ActIdentifier.isCelex(subject)) {
        continue;
      }
      var code = row.find("role").map(CellarAmendments::code).orElse("");
      var role = new AnUnknownTypeChangesNoWords(code, row.get("location")).answer();
      if (role == Role.OTHER) {
        unknown.add(code);
      }
      Stream.of("from", "until")
          .flatMap(name -> row.find(name).stream())
          .filter(value -> !CellarDates.isADay(value))
          .forEach(value -> notDays.add(subject + " " + row.get("location") + " " + value));
      amendments.add(
          new Amendment(
              new ActIdentifier(subject),
              Location.parse(row.get("location")),
              new APageNamesAPlaceAsEurLexDoes(
                      row.get("location"), labels(row.find("labels").orElse("")))
                  .answer(),
              role,
              row.find("from")
                  .flatMap(value -> new CellarDates.APlaceholderIsNoDay(value).answer())
                  .orElse(null),
              row.find("until")
                  .flatMap(value -> new CellarDates.APlaceholderIsNoDay(value).answer())
                  .orElse(null),
              languages(row.find("languages").orElse(""))));
    }
    if (!unknown.isEmpty()) {
      LOG.warn("{}: amendments of a role this doesn't know, kept as OTHER: {}", base, unknown);
    }
    if (!notDays.isEmpty()) {
      LOG.warn(
          "{}: {} amendment(s) with a day Cellar writes in a form this can't read, read as no day:"
              + " {}",
          base,
          notDays.size(),
          notDays);
    }
    return amendments;
  }

  /**
   * Reads the English words of the codes of a location, as {@code amendments.rq} gives them: the
   * URI of each code's concept and its words, separated by a space, for each code, separated by
   * {@code |}. For example, {@code http://…/fd_370/AN annex|http://…/fd_370/PO point}.
   */
  private static Map<String, String> labels(String labels) {
    var words = new HashMap<String, String>();
    for (var label : labels.split("\\|", -1)) {
      var space = label.indexOf(' ');
      if (space > 0) {
        words.put(label.substring(0, space), label.substring(space + 1));
      }
    }
    return words;
  }

  /**
   * Reads Cellar's list of languages as ISO 639-1 codes, for example {@code SV, PL}. An empty list
   * gives no languages. It leaves out codes it does not know.
   */
  private static Set<Language> languages(String list) {
    var languages = EnumSet.noneOf(Language.class);
    for (var iso : list.toLowerCase(Locale.ROOT).split("[\\s,;]+", -1)) {
      Arrays.stream(Language.values())
          .filter(language -> language.iso().equals(iso))
          .forEach(languages::add);
    }
    return languages;
  }

  /**
   * Returns the code of an authority value, for example {@code R} for {@code {R|…}}. If the value
   * is not an authority value, it returns the value.
   */
  private static String code(String value) {
    var matcher = CODE.matcher(value);
    return matcher.find() ? matcher.group(1) : value;
  }
}
