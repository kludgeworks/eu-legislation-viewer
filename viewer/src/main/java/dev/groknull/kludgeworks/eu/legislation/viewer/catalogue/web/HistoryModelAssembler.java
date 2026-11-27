// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiHistoryController.HistoryModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

/** Assembles the hypermedia representations of an act's history on a day in the API. */
@Component
class HistoryModelAssembler
    implements RepresentationModelAssembler<History, EntityModel<HistoryModel>> {

  /**
   * Returns the representation of an act's history on a day, or of two days: its state and each
   * amending act as it stands on that day, linked with {@code self} and {@code up}, the history of
   * the act for each day.
   */
  @Override
  public EntityModel<HistoryModel> toModel(History history) {
    var address = new ApiActAddress(history.act().id(), history.language());
    var day = history.day();
    var first = history.first();
    return EntityModel.of(
        HistoryModel.of(history),
        (first == null
                ? AddressLinks.linkTo(methodOn(ApiHistoryController.class).history(address, day))
                : AddressLinks.linkTo(
                    methodOn(ApiHistoryController.class).between(address, first, day)))
            .withSelfRel(),
        AddressLinks.linkTo(methodOn(ApiHistoryController.class).overTime(address))
            .withRel(IanaLinkRelations.UP));
  }
}
