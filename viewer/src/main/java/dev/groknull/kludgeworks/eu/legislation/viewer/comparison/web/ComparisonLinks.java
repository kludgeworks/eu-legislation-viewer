// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;
import org.springframework.hateoas.UriTemplate;
import org.springframework.hateoas.server.EntityLinks;
import org.springframework.hateoas.server.mvc.WebMvcLinkBuilderFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriUtils;

/** Hypermedia links for comparisons and differences in the API. */
@Component
class ComparisonLinks {

  /** {@code linkTo} with the resolver that writes a comparison address into the path of a link. */
  private static final WebMvcLinkBuilderFactory LINKS = new WebMvcLinkBuilderFactory();

  static {
    LINKS.setUriComponentsContributors(List.of(new ApiComparisonAddressResolver()));
  }

  private final EntityLinks links;

  ComparisonLinks(EntityLinks links) {
    this.links = links;
  }

  /**
   * Returns the link to the comparison at {@code address}, limited to {@code amendingAct} if it is
   * given.
   */
  Link at(ApiComparisonAddress address, @Nullable String amendingAct, LinkRelation relation) {
    return Link.of(
        LINKS
            .linkTo(methodOn(ApiComparisonController.class).comparison(address, amendingAct))
            .toUri()
            .toString(),
        relation);
  }

  Link up(ActIdentifier celex) {
    return links.linkToItemResource(Act.class, celex).withRel(IanaLinkRelations.UP);
  }

  /**
   * Returns the template of a difference of a comparison. Its variable {@code difference} is the
   * path of the difference ({@link DifferenceId#path}).
   */
  static UriTemplate differenceTemplate(Link comparison) {
    var href = comparison.getHref();
    var query = href.indexOf('?');
    var path = query < 0 ? href : href.substring(0, query);
    return UriTemplate.of(
        path + "/differences/{+difference}" + (query < 0 ? "" : href.substring(query)));
  }

  /**
   * Returns the address of the difference {@code id} of a comparison: its path under {@code
   * differences} ({@link DifferenceId#path}). The {@code /} of the path stays.
   */
  static String differenceHref(Link comparison, DifferenceId id) {
    var href = comparison.getHref();
    var query = href.indexOf('?');
    var path = query < 0 ? href : href.substring(0, query);
    return path
        + "/differences/"
        + Arrays.stream(id.path().split("/", -1))
            .map(segment -> UriUtils.encodePathSegment(segment, StandardCharsets.UTF_8))
            .collect(Collectors.joining("/"))
        + (query < 0 ? "" : href.substring(query));
  }
}
