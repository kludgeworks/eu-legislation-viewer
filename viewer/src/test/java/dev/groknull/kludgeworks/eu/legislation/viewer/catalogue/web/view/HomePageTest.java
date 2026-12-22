// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ResourceType;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class HomePageTest {
  private static final Words WORDS = Words.in(Locale.UK);

  @Test
  void splitsATitleAfterItsDateWhoseSpacesDontBreak() {
    // This is the title as Cellar has it, with a no-break space between the day and the month.
    var match =
        new Searches.Match(
            new ActIdentifier("32021D2147"),
            new Eli("dec/2021/2147"),
            new ResourceType("DEC"),
            "Commission Decision (EU) 2021/2147 of 3 December 2021 on the approval of civil"
                + " aviation security equipment with ‘EU Stamp’ marking (Text with EEA relevance)",
            true,
            List.of());

    var page =
        HomePage.found(
            "aviation security",
            Searches.Kind.ALL,
            1,
            20,
            new Searches.Found(List.of(match), false),
            Citing.number());

    assertThat(page).isInstanceOf(HomePage.Results.class);
    var row = ((HomePage.Results) page).rows().getFirst();
    assertThat(row.head()).isEqualTo("Commission Decision (EU) 2021/2147 of 3\u00a0December 2021");
    assertThat(row.rest())
        .isEqualTo(
            "on the approval of civil aviation security equipment with ‘EU Stamp’ marking (Text"
                + " with EEA relevance)");
    assertThat(WORDS.text(row.kind())).isEqualTo("Decision");
    assertThat(row.href()).isEqualTo("/eli/dec/2021/2147/eng");
  }

  @Test
  void namesTheKindOfAnActFromItsResourceTypeElseFromItsCelexNumber() {
    assertThat(kind("32015R1998", "REG_IMPL", List.of())).isEqualTo("Implementing Regulation");
    assertThat(kind("32002D0584", "DEC_ENTSCHEID", List.of())).isEqualTo("Decision");
    assertThat(kind("32003H0361", "RECO", List.of())).isEqualTo("RECO");
    assertThat(kind("32013L0036", null, List.of())).isEqualTo("Directive");
    assertThat(
            kind(
                "32026R0449",
                "REG_IMPL",
                List.of(new Searches.Amends(new ActIdentifier("32015R1998"), null))))
        .isEqualTo("Amending act");
  }

  private static String kind(String celex, @Nullable String type, List<Searches.Amends> amends) {
    var match =
        new Searches.Match(
            new ActIdentifier(celex),
            null,
            type == null ? null : new ResourceType(type),
            "A title",
            true,
            amends);
    var page =
        (HomePage.Results)
            HomePage.found(
                "title",
                Searches.Kind.ALL,
                1,
                20,
                new Searches.Found(List.of(match), false),
                Citing.number());
    return WORDS.text(page.rows().getFirst().kind());
  }
}
