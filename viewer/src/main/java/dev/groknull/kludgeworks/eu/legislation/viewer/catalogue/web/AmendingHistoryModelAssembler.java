// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.AmendingHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiHistoryController.AmendingHistoryModel;
import java.util.List;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

/** Assembles the hypermedia representation of one amending act in the history of an act. */
@Component
class AmendingHistoryModelAssembler
    implements RepresentationModelAssembler<AmendingHistory, EntityModel<AmendingHistoryModel>> {
  private final Citations citations;

  AmendingHistoryModelAssembler(Citations citations) {
    this.citations = citations;
  }

  /**
   * Returns the representation of an amending act in the history of an act on a day: how it stands
   * and each of its changes, linked with {@code self} and {@code up}, the history of the act on the
   * day.
   */
  @Override
  public EntityModel<AmendingHistoryModel> toModel(AmendingHistory history) {
    var address = new ApiActAddress(history.act().id(), history.language());
    var day = history.day();
    return EntityModel.of(
        AmendingHistoryModel.of(
            history, citations.of(history.act(), history.language(), List.of(history.amending()))),
        AddressLinks.linkTo(
                methodOn(ApiHistoryController.class).amending(address, day, history.amending()))
            .withSelfRel(),
        AddressLinks.linkTo(methodOn(ApiHistoryController.class).history(address, day))
            .withRel(IanaLinkRelations.UP));
  }
}
