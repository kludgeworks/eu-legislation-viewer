// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Kind;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Tag;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import java.util.List;
import java.util.Map;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.server.EntityLinks;
import org.springframework.hateoas.server.LinkBuilder;
import org.springframework.hateoas.server.core.AbstractEntityLinks;
import org.springframework.hateoas.server.mvc.BasicLinkBuilder;

/** What the tests of the comparisons in the API share: a difference, and the links to an act. */
final class ComparisonFixtures {
  private ComparisonFixtures() {}

  /** A change of point 1.2 of the annex, as the act of the comparison tests has it. */
  static Difference difference() {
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
        new Difference.Tags(List.of(new Tag("32019R0103", Modification.REPLACED, null)), List.of()),
        null,
        List.of());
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
          return linkFor(type).slash(ActIdentifier.class.cast(id).celex());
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
