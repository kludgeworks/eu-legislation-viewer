// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.catalogue.model;

import dev.kludgeworks.eulaw.catalogue.ActIdentifier;
import dev.kludgeworks.eulaw.catalogue.Citation;
import dev.kludgeworks.eulaw.rules.Rule;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * {@snippet lang="properties" file="catalogue/search.feature" region="a-citation-goes-to-one-act"}
 *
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
        .filter(each -> {
          var kind = citation.kind();
          return kind == null || kind.isLetter(each.act().celex().substring(5, 6));
        })
        .filter(each -> {
          var type = each.type();
          var subtype = citation.subtype();
          return subtype == null || (type != null && type.code().endsWith("_" + subtype.name()));
        })
        .sorted(
            Comparator.<Citation.Candidate, Boolean>comparing(each -> !asTyped(citation, each))
                .thenComparing(each -> {
                  var written = each.written();
                  return written == null || written.no() != citation.no();
                })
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
