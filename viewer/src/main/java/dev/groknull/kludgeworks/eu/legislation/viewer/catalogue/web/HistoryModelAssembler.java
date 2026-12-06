// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiHistoryController.HistoryModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiLinks;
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
   * the act for each day. The history on one day also has {@code av:amending}, one amending act
   * with each of its changes, and {@code av:provision}, the history of one provision of the text of
   * the day.
   */
  @Override
  public EntityModel<HistoryModel> toModel(History history) {
    var address = new ApiActAddress(history.act().id(), history.language());
    var day = history.day();
    var first = history.first();
    var self =
        (first == null
                ? AddressLinks.linkTo(methodOn(ApiHistoryController.class).history(address, day))
                : AddressLinks.linkTo(
                    methodOn(ApiHistoryController.class).between(address, first, day)))
            .withSelfRel();
    var up =
        AddressLinks.linkTo(methodOn(ApiHistoryController.class).overTime(address))
            .withRel(IanaLinkRelations.UP);
    var model = EntityModel.of(HistoryModel.of(history), self, up);
    return first == null
        ? model.add(
            ApiLinks.template(self, "/amending/{amending}", Relation.AMENDING.rel()),
            ApiLinks.template(self, "/provisions/{+provision}", Relation.PROVISION.rel()))
        : model;
  }
}
