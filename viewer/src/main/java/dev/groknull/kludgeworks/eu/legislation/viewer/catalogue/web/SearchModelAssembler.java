// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiSearchController.SearchModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiSearchController.Searched;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

/** Assembles the hypermedia representation of one page of a search. */
@Component
class SearchModelAssembler
    implements RepresentationModelAssembler<Searched, EntityModel<SearchModel>> {

  /**
   * Returns the representation of one page of a search, linked with {@code self}, with {@code next}
   * where there are more acts, and with {@code prev} after the first page.
   */
  @Override
  public EntityModel<SearchModel> toModel(Searched searched) {
    var model = EntityModel.of(SearchModel.of(searched), page(searched, 0, IanaLinkRelations.SELF));
    if (searched.found().more()) {
      model.add(page(searched, 1, IanaLinkRelations.NEXT));
    }
    if (searched.page() > 1) {
      model.add(page(searched, -1, IanaLinkRelations.PREV));
    }
    return model;
  }

  /** Returns the link to the page that is {@code step} pages after the page of {@code searched}. */
  private static Link page(Searched searched, int step, LinkRelation relation) {
    var query = searched.query();
    return linkTo(
            methodOn(ApiSearchController.class)
                .search(query.typed(), query.kind().code(), searched.page() + step))
        .withRel(relation);
  }
}
