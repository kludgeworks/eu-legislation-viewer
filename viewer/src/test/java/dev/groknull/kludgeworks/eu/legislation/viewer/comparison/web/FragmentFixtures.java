// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Laws;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.OneActCellar;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Today;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.application.CatalogueApis;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparison;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Versions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.application.ComparedTextService;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.Asking;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.TheChangesOfAnAct;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhenItApplies;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.attribution.WhoMadeIt;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Comparing;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Differ;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.NeighboursOfAText;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.model.Wording;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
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

    /** Answers what a comparison asks: the bean {@code laws} sets its answers. */
    @Bean
    Histories histories() {
      return Mockito.mock();
    }

    /** From when a change applies, from the rule books of the comparison. */
    @Bean
    WhenItApplies whenItApplies() {
      return ComparisonServices.get(WhenItApplies.class);
    }

    /** Who made a difference, from the rule books of the comparison. */
    @Bean
    WhoMadeIt whoMadeIt() {
      return ComparisonServices.get(WhoMadeIt.class);
    }

    /** The changes of one act, from the rule books of the comparison. */
    @Bean
    TheChangesOfAnAct theChangesOfAnAct() {
      return ComparisonServices.get(TheChangesOfAnAct.class);
    }

    /** The neighbours of the differences, from the rule books of the comparison. */
    @Bean
    NeighboursOfAText neighboursOfAText() {
      return ComparisonServices.get(NeighboursOfAText.class);
    }

    /** The reader of blocks, from the rule books of the comparison. */
    @Bean
    Wording wording() {
      return ComparisonServices.get(Wording.class);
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
                    ComparisonServices.get(WhoMadeIt.class),
                    OneActCellar.ACT,
                    versions.included(),
                    from,
                    to,
                    difference,
                    List.of(),
                    List.of()))));
  }

  /**
   * The comparison of the sample texts of the act of {@link OneActCellar}: the text of 22 March
   * 2026 as text 1, and of 1 October 2026 as text 2.
   */
  static Comparison sample() {
    return Sample.COMPARISON;
  }

  /** The difference of {@link #sample} that {@code id} identifies, if it has one. */
  static Optional<Difference> sampleDifference(DifferenceId id) {
    return sample().differences().stream().filter(id::identifies).findFirst();
  }

  /** The outline of the later text of {@link #sample}. */
  static Outline outline() {
    return LegalTexts.outline(Sample.LATER);
  }

  /** The differences of {@link #sample}, each with who made it. */
  static Optional<Attributions.Compared> attributed(Versions versions, Version from, Version to) {
    var who = ComparisonServices.get(WhoMadeIt.class);
    var comparison = sample();
    return Optional.of(
        new Attributions.Compared(
            comparison,
            comparison.to(),
            LegalTexts.outline(Sample.EARLIER),
            outline(),
            new Amended(Map.of(), 0),
            comparison.differences().stream()
                .map(each ->
                    Asking.attributed(
                        who,
                        OneActCellar.ACT,
                        versions.included(),
                        from,
                        to,
                        each,
                        List.of(),
                        List.of()))
                .toList()));
  }

  /** The texts of {@link #sample}, compared one time. */
  private static final class Sample {
    static final Element EARLIER = LegalTexts.stored("02015R1998-20260322");
    static final Element LATER = LegalTexts.stored("02015R1998-20261001");
    static final Comparison COMPARISON = compare();

    private static Comparison compare() {
      var compared = Comparing.differences(ComparisonServices.get(Differ.class), EARLIER, LATER);
      return new Comparison(
          new TextId(1),
          new TextId(2),
          compared.differences(),
          compared.closing(),
          compared.withoutPreamble());
    }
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
