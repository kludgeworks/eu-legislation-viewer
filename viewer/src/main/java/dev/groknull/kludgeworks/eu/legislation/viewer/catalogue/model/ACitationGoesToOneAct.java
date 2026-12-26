// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Citation;
import dev.groknull.kludgeworks.eu.legislation.viewer.rules.Rule;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A citation names acts of the type and subtype that the reader typed, if any. The acts have the
 * year and number of the citation in either order. The acts with the number as typed come first. In
 * each group, acts whose "No" agrees with the citation come first, then CELEX order. The answer is
 * the acts that the citation names. The search goes to the first act if there is one. {@link
 * Citations} asks it.
 *
 * @param citation the citation that the reader typed
 * @param candidates the acts whose year and number are the two numbers of the citation
 */
public record ACitationGoesToOneAct(Citation citation, List<Citation.Candidate> candidates)
    implements Rule<List<ActIdentifier>> {

  /** The spaces between the words of a title. A title of Cellar can have a no-break space. */
  private static final Pattern SPACES = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

  public ACitationGoesToOneAct {
    candidates = List.copyOf(candidates);
  }

  @Override
  public List<ActIdentifier> answer() {
    return candidates.stream()
        .filter(each ->
            citation.kind().isEmpty() || each.act().celex().substring(5, 6).equals(citation.kind()))
        .filter(each ->
            citation.subtype().isEmpty()
                || each.type() != null && each.type().code().endsWith("_" + citation.subtype()))
        .sorted(
            Comparator.<Citation.Candidate, Boolean>comparing(each -> !asTyped(citation, each))
                .thenComparing(
                    each -> each.written() == null || each.written().no() != citation.no())
                .thenComparing(each -> each.act().celex()))
        .map(Citation.Candidate::act)
        .distinct()
        .toList();
  }

  private static boolean asTyped(Citation citation, Citation.Candidate candidate) {
    var written = candidate.written();
    if (written == null || !written.number().equals(citation.numbers())) {
      return false;
    }
    var title = SPACES.matcher(candidate.title()).replaceAll("").toUpperCase(Locale.ROOT);
    return (!citation.no() || written.no())
        && (citation.designation().isEmpty() || title.contains("(" + citation.designation() + ")"))
        && (citation.suffix().isEmpty()
            || title.contains(written.number() + "/" + citation.suffix()));
  }
}
