// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionOnADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiHistoryController.ProvisionHistoryModel;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

/** Assembles the hypermedia representation of the history of one provision in the API. */
@Component
class ProvisionHistoryModelAssembler
    implements RepresentationModelAssembler<ProvisionOnADay, EntityModel<ProvisionHistoryModel>> {
  private final Citations citations;

  ProvisionHistoryModelAssembler(Citations citations) {
    this.citations = citations;
  }

  /**
   * Returns the representation of the history of a provision of a text on a day: the acts that
   * changed it, linked with {@code self} and {@code up}, the history of the act on the day. The
   * path of the provision follows {@code /provisions/}, each segment of it encoded.
   */
  @Override
  public EntityModel<ProvisionHistoryModel> toModel(ProvisionOnADay history) {
    var address = new ApiActAddress(history.overTime().act().id(), history.overTime().language());
    var up =
        AddressLinks.linkTo(methodOn(ApiHistoryController.class).history(address, history.day()))
            .withRel(IanaLinkRelations.UP);
    var path =
        Arrays.stream(history.provision().path().split("/"))
            .map(segment -> URLEncoder.encode(segment, StandardCharsets.UTF_8))
            .collect(Collectors.joining("/"));
    return EntityModel.of(
        ProvisionHistoryModel.of(
            history,
            citations.of(history.overTime().act(), history.overTime().language(), history.named())),
        Link.of(up.getHref() + "/provisions/" + path).withSelfRel(),
        up);
  }
}
