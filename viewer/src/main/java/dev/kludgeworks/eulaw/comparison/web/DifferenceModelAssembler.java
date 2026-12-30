// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison.web;

import dev.kludgeworks.eulaw.catalogue.Amended;
import dev.kludgeworks.eulaw.catalogue.Histories;
import dev.kludgeworks.eulaw.comparison.Attributed;
import dev.kludgeworks.eulaw.comparison.Difference;
import dev.kludgeworks.eulaw.comparison.DifferenceId;
import dev.kludgeworks.eulaw.comparison.Ends;
import dev.kludgeworks.eulaw.comparison.attribution.WhoMadeIt;
import dev.kludgeworks.eulaw.comparison.web.ApiComparisonController.DifferenceModel;
import dev.kludgeworks.eulaw.comparison.web.ApiComparisonController.DifferenceSummary;
import dev.kludgeworks.eulaw.content.Content;
import dev.kludgeworks.eulaw.site.ApiLinks;
import org.jspecify.annotations.Nullable;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

/** Assembles the hypermedia representation of a single difference in the API. */
@Component
class DifferenceModelAssembler {

  /** The JSON Schema of a difference, in version 1 of the API. */
  static final String DIFFERENCE_SCHEMA = "/api/schemas/v1/difference.schema.json";

  private final Content content;
  private final ComparisonLinks links;
  private final Histories histories;
  private final WhoMadeIt who;

  DifferenceModelAssembler(
      Content content, ComparisonLinks links, Histories histories, WhoMadeIt who) {
    this.content = content;
    this.links = links;
    this.histories = histories;
    this.who = who;
  }

  /**
   * Returns the representation of a single difference: links to its canonical address, {@code up}
   * (the comparison), and {@code describedby} schema.
   *
   * @param attributed the difference with who made it
   * @param whole the difference with its occurrence whole
   */
  EntityModel<DifferenceModel> toModel(
      ApiComparisonAddress address,
      @Nullable String amendingAct,
      Ends ends,
      Attributed attributed,
      Difference whole,
      Amended amended) {
    var comparison = links.at(address, amendingAct, IanaLinkRelations.UP);
    var cited =
        histories.cited(
            ends.act(), ends.language(), ends.included().through(ends.timeline().latest()));
    return EntityModel.of(
        new DifferenceModel(
            DifferenceSummary.of(
                ends.act(),
                attributed,
                who.amendmentsAroundAndIn(amended, attributed.difference()),
                cited),
            content.publicWording(whole.shown()),
            content.publicOccurrence(whole.shown())),
        Link.of(ComparisonLinks.differenceHref(comparison, DifferenceId.of(whole))),
        comparison,
        ApiLinks.schema(DIFFERENCE_SCHEMA));
  }
}
