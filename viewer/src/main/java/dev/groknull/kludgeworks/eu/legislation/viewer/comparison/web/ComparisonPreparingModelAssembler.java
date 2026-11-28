// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.ApiComparisonController.Preparing;
import org.jspecify.annotations.Nullable;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.mediatype.hal.HalModelBuilder;
import org.springframework.stereotype.Component;

/** Assembles the representation of a comparison whose texts are still being prepared. */
@Component
class ComparisonPreparingModelAssembler {

  private final ComparisonLinks links;

  ComparisonPreparingModelAssembler(ComparisonLinks links) {
    this.links = links;
  }

  /**
   * Returns the representation of a comparison whose texts are still being prepared: links to
   * {@code self} and {@code up} (the act).
   */
  public RepresentationModel<?> toModel(
      ApiComparisonAddress address, @Nullable String amendingAct) {
    return HalModelBuilder.halModelOf(Preparing.of(address))
        .link(links.at(address, amendingAct, IanaLinkRelations.SELF))
        .link(links.up(address.act()))
        .build();
  }
}
