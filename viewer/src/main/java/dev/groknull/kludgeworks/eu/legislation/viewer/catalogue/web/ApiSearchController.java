// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiActResources.ACTS;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Searches;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * The search for acts by the words of their title, in the API: {@link Searches}. For example,
 * {@code /api/acts?q=aviation+security&type=regulation}.
 */
@RestController
@RequestMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
class ApiSearchController {
  /** The number of acts on one page. */
  private static final int PAGE = 20;

  private final Searches search;
  private final SearchModelAssembler assembler;

  ApiSearchController(Searches search, SearchModelAssembler assembler) {
    this.search = search;
    this.assembler = assembler;
  }

  /**
   * Returns one page of the acts whose title has the words of {@code q}, the closest match first.
   * {@code type} limits the acts to a kind: {@code all}, {@code regulation}, {@code directive},
   * {@code decision} or {@code amending}. Pages start at 1. Returns 400 if {@code q} has no words,
   * for a kind that does not exist, and for a page before the first.
   *
   * <ul>
   *   <li>{@code next}: the page after, where there are more acts.
   *   <li>{@code prev}: the page before.
   * </ul>
   */
  @GetMapping(path = ACTS, params = "q")
  EntityModel<SearchModel> search(
      @RequestParam String q,
      @RequestParam(defaultValue = "all") String type,
      @RequestParam(defaultValue = "1") int page) {
    var kind =
        Searches.Kind.of(type)
            .orElseThrow(() ->
                new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a kind of act: " + type));
    if (page < 1) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Not a page: " + page);
    }
    var size = PAGE;
    var query =
        Searches.Query.of(q, kind, (page - 1) * size, size)
            .orElseThrow(
                () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "No words to search by"));
    return assembler.toModel(new Searched(query, page, search.matching(query)));
  }

  /**
   * One page of a search, with what was asked for.
   *
   * @param query the search
   * @param page the number of the page, from 1
   * @param found what the search found
   */
  record Searched(Searches.Query query, int page, Searches.Found found) {}

  /**
   * One page of a search, as the API shows it.
   *
   * @param words the words that the search used, in lower case
   * @param type the kind of act that the search is limited to. For example, {@code regulation}.
   * @param page the number of the page, from 1
   * @param size the most acts that a page has
   * @param more whether there are more acts after this page
   * @param acts the acts, the closest match first
   */
  record SearchModel(
      List<String> words, String type, int page, int size, boolean more, List<MatchModel> acts) {
    SearchModel {
      words = List.copyOf(words);
      acts = List.copyOf(acts);
    }

    static SearchModel of(Searched searched) {
      var query = searched.query();
      return new SearchModel(
          query.words(),
          query.kind().code(),
          searched.page(),
          query.size(),
          searched.found().more(),
          searched.found().acts().stream().map(MatchModel::of).toList());
    }
  }

  /**
   * An act that a search found.
   *
   * @param celex its CELEX number
   * @param eli the path of its ELI, for example {@code reg_impl/2015/1998}. Older acts have none.
   * @param type its resource type, as Cellar's code. For example, {@code REG_IMPL}. Null if the
   *     data has none.
   * @param title its title in English
   * @param inForce whether it is in force
   * @param amends the acts that it amends. Empty for an act that amends none.
   */
  record MatchModel(
      String celex,
      @Nullable String eli,
      @Nullable String type,
      String title,
      boolean inForce,
      List<AmendsModel> amends) {
    MatchModel {
      amends = List.copyOf(amends);
    }

    static MatchModel of(Searches.Match match) {
      var type = match.type();
      return new MatchModel(
          match.id().celex(),
          path(match.eli()),
          type == null ? null : type.code(),
          match.title(),
          match.inForce(),
          match.amends().stream()
              .map(each -> new AmendsModel(each.id().celex(), path(each.eli())))
              .toList());
    }

    private static @Nullable String path(@Nullable Eli eli) {
      return eli == null ? null : eli.path();
    }
  }

  /**
   * An act that a found act amends.
   *
   * @param celex its CELEX number
   * @param eli the path of its ELI, or null if the data has none
   */
  record AmendsModel(String celex, @Nullable String eli) {}
}
