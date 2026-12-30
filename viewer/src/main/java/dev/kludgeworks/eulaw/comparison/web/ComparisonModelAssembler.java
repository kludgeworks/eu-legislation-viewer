// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.web;

import static dev.kludgeworks.eulaw.comparison.web.ApiComparisonController.DIFFERENCE;

import dev.kludgeworks.eulaw.catalogue.ActIdentifier;
import dev.kludgeworks.eulaw.catalogue.Histories;
import dev.kludgeworks.eulaw.comparison.Attributions;
import dev.kludgeworks.eulaw.comparison.DifferenceId;
import dev.kludgeworks.eulaw.comparison.Ends;
import dev.kludgeworks.eulaw.comparison.attribution.TheChangesOfAnAct;
import dev.kludgeworks.eulaw.comparison.attribution.WhoMadeIt;
import dev.kludgeworks.eulaw.comparison.web.ApiComparisonController.ComparisonModel;
import dev.kludgeworks.eulaw.comparison.web.ApiComparisonController.DifferenceSummary;
import java.util.List;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.mediatype.hal.HalModelBuilder;
import org.springframework.stereotype.Component;

/** Assembles the hypermedia representation of a comparison between two versions in the API. */
@Component
class ComparisonModelAssembler {

  private final ComparisonLinks links;
  private final Histories histories;
  private final WhoMadeIt who;
  private final TheChangesOfAnAct changes;

  ComparisonModelAssembler(
      ComparisonLinks links, Histories histories, WhoMadeIt who, TheChangesOfAnAct changes) {
    this.links = links;
    this.histories = histories;
    this.who = who;
    this.changes = changes;
  }

  /**
   * Returns the representation of a comparison whole: each difference embedded as {@code item},
   * {@code self}, {@code up} (the act), and {@code av:difference} (URI template, by the path of a
   * difference: {@link DifferenceId#path}).
   *
   * @param between the amending acts between the two texts
   */
  RepresentationModel<?> toModel(
      ApiComparisonAddress address,
      Ends ends,
      Attributions.Compared attributed,
      List<ActIdentifier> between) {
    var only = ends.only();
    var self = links.at(address, only == null ? null : only.celex(), IanaLinkRelations.SELF);
    var cited =
        histories.cited(
            ends.act(), ends.language(), ends.included().through(ends.timeline().latest()));
    return HalModelBuilder.halModelOf(
            ComparisonModel.of(
                address, ends, attributed, between, cited, changes.summary(attributed.each())))
        .embed(
            attributed.each().stream()
                .map(each ->
                    EntityModel.of(
                            DifferenceSummary.of(
                                ends.act(),
                                each,
                                who.amendmentsAroundAndIn(attributed.amended(), each.difference()),
                                cited))
                        .add(
                            Link.of(
                                ComparisonLinks.differenceHref(
                                    self, DifferenceId.of(each.difference())))))
                .toList(),
            IanaLinkRelations.ITEM)
        .link(self)
        .link(links.up(address.act()))
        .link(Link.of(ComparisonLinks.differenceTemplate(self), DIFFERENCE))
        .build();
  }
}
