// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.DatesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheLawOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Today;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Versions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application.ComparedTextService;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.Asking;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.TheChangesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhenItApplies;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.NeighboursOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Wording;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Release;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.mockito.Mockito;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.server.EntityLinks;
import org.springframework.hateoas.server.LinkBuilder;
import org.springframework.hateoas.server.core.AbstractEntityLinks;
import org.springframework.hateoas.server.mvc.BasicLinkBuilder;

/**
 * What the tests of the comparison's fragments share: the act of {@link OneActCellar} with its
 * texts built or not, and the release and the clock that the test slice leaves out.
 */
final class FragmentFixtures {
  private FragmentFixtures() {}

  /**
   * The act of {@link OneActCellar} with its texts built, in {@code language}: the version from
   * 2026-03-22 as text 1, from 2026-10-01 as text 2, the others as text 9.
   */
  static Preparation built(Language language) {
    var texts = new LinkedHashMap<Version, Text>();
    OneActCellar.ACT
        .timeline()
        .versions()
        .forEach(version ->
            texts.put(
                version,
                new Text.Ready(
                    new TextId(
                        switch (version.date().toString()) {
                          case "2026-03-22" -> 1;
                          case "2026-10-01" -> 2;
                          default -> 9;
                        }))));
    return new Preparation(
        OneActCellar.CELEX,
        language,
        Instant.parse("2026-11-06T08:00:00Z"),
        null,
        texts,
        List.of(),
        0);
  }

  /** The act of {@link OneActCellar} while none of its texts is built, in {@code language}. */
  static Preparation queued(Language language) {
    var texts = new LinkedHashMap<Version, Text>();
    OneActCellar.ACT
        .timeline()
        .versions()
        .forEach(version -> texts.put(version, new Text.Waiting(0)));
    return new Preparation(
        OneActCellar.CELEX,
        language,
        Instant.parse("2026-11-06T08:00:00Z"),
        null,
        texts,
        List.of(),
        0);
  }

  /** The beans of the fragments that the test slice leaves out. */
  @TestConfiguration(proxyBeanMethods = false)
  @Import(ComparedTextService.class)
  static class Pages {
    /** The fragments ask the catalogue only what a comparison asks: the API asks the rest. */
    @Bean
    Laws laws(Histories histories) {
      Laws laws = Mockito.mock();
      CatalogueApis.answer(histories, laws);
      return laws;
    }

    /** The fragments do not ask for the amending acts between two texts: the API does. */
    @Bean
    Histories histories() {
      return Mockito.mock();
    }

    /** The history of an act, from the rule book of the catalogue: the test slice has no rules. */
    @Bean
    TheHistory theHistory() {
      return RuleBooks.catalogue(TheHistory.class);
    }

    /** The versions of an act, from the rule book of the catalogue. */
    @Bean
    TheVersions theVersions() {
      return RuleBooks.catalogue(TheVersions.class);
    }

    /** The dates of an act, from the rule book of the catalogue. */
    @Bean
    DatesOfAnAct datesOfAnAct() {
      return RuleBooks.catalogue(DatesOfAnAct.class);
    }

    /** From when a change applies, from the rule books of the comparison. */
    @Bean
    WhenItApplies whenItApplies() {
      return RuleBooks.comparison(WhenItApplies.class);
    }

    /** Who made a difference, from the rule books of the comparison. */
    @Bean
    WhoMadeIt whoMadeIt() {
      return RuleBooks.comparison(WhoMadeIt.class);
    }

    /** The changes of one act, from the rule books of the comparison. */
    @Bean
    TheChangesOfAnAct theChangesOfAnAct() {
      return RuleBooks.comparison(TheChangesOfAnAct.class);
    }

    /** The neighbours of the differences, from the rule books of the comparison. */
    @Bean
    NeighboursOfAText neighboursOfAText() {
      return RuleBooks.comparison(NeighboursOfAText.class);
    }

    /** The reader of blocks, from the rule books of the comparison. */
    @Bean
    Wording wording() {
      return RuleBooks.comparison(Wording.class);
    }

    /** The text and the law of an act, from the rule book of the catalogue. */
    @Bean
    TheLawOfAnAct theLawOfAnAct() {
      return RuleBooks.catalogue(TheLawOfAnAct.class);
    }

    /** The citations of acts, from the rule book of the catalogue. */
    @Bean
    Citations citations() {
      return RuleBooks.catalogue(Citations.class);
    }

    @Bean
    Release release() {
      return new Release("2026.11.5");
    }

    /** Today is 6 November 2026: a fixed stand-in for the app's bean. */
    @Bean
    Today sixthOfNovember2026() {
      return new Today() {
        @Override
        public LocalDate today() {
          return LocalDate.of(2026, 11, 6);
        }

        @Override
        public Instant now() {
          return Instant.parse("2026-11-06T08:00:00Z");
        }
      };
    }
  }

  /** A change of point 1.2 of the annex, as the act of the comparison tests has it. */
  static Difference difference() {
    return difference("32019R0103");
  }

  private static Difference difference(String celex) {
    var occurrence = new Element("occurrence", Map.of("eId", "anx/pnt_1.2"), List.of(), "");
    return new Difference(
        "anx/pnt_1.2",
        Kind.CHANGED,
        new Sibling("anx/pnt_1.2", "level", "1.2"),
        occurrence,
        3,
        1,
        new Difference.Where("anx/pnt_1", null, "anx/pnt_1.2", null),
        Difference.Before.nothing(),
        new Difference.Tags(List.of(new Tag(celex, Modification.REPLACED, null)), List.of()),
        null,
        List.of());
  }

  /** A change that 2026/449 made, for a test of the comparison ends. */
  static Optional<Attributions.Compared> changedBy2026_449(
      Versions versions, Version from, Version to) {
    var difference = difference("32026R0449");
    var after = new TextId(2);
    return Optional.of(
        new Attributions.Compared(
            new Comparison(
                new TextId(from.date().equals(LocalDate.of(2026, 3, 22)) ? 1 : 9),
                after,
                List.of(difference),
                List.of(),
                null),
            after,
            Outline.empty(),
            Outline.empty(),
            new Amended(Map.of(), 0),
            List.of(
                Asking.attributed(
                    RuleBooks.comparison(WhoMadeIt.class),
                    OneActCellar.ACT,
                    versions.included(),
                    from,
                    to,
                    difference,
                    List.of(),
                    List.of()))));
  }

  /** Links to an act, as the catalogue gives them. */
  @TestConfiguration
  static class ActLinks {
    @Bean
    EntityLinks actLinks() {
      return new AbstractEntityLinks() {
        @Override
        public boolean supports(Class<?> type) {
          return Act.class.equals(type);
        }

        @Override
        public LinkBuilder linkFor(Class<?> type) {
          return BasicLinkBuilder.linkToCurrentMapping().slash("api").slash("acts");
        }

        @Override
        public LinkBuilder linkFor(Class<?> type, Object... parameters) {
          return linkFor(type);
        }

        @Override
        public LinkBuilder linkForItemResource(Class<?> type, Object id) {
          return linkFor(type).slash(((ActIdentifier) id).celex());
        }

        @Override
        public Link linkToCollectionResource(Class<?> type) {
          return linkFor(type).withSelfRel();
        }

        @Override
        public Link linkToItemResource(Class<?> type, Object id) {
          return linkForItemResource(type, id).withSelfRel();
        }
      };
    }
  }
}
