// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CatalogueServices;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.Optional;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/** Gives a test of a page the citations of acts, as a controller asks {@link Citations}. */
public final class Citing {
  private static final Citations CITATIONS = CatalogueServices.get(Citations.class);

  private Citing() {}

  /** Returns how a page of {@code act} cites an act that {@code act} names. */
  public static Function<ActIdentifier, String> cite(Act act) {
    return each -> CITATIONS.cited(act, each);
  }

  /** Returns how a page cites an act by its number alone. */
  public static Function<ActIdentifier, String> plain() {
    return CITATIONS::cited;
  }

  /** Returns the number of an act to show, as the results of a search show it. */
  public static Function<ActIdentifier, Optional<String>> number() {
    return each -> CITATIONS.number(each, "");
  }

  /** Returns the title of {@code each}, as the page of an amending act shows it. */
  public static History.@Nullable Title title(Act act, ActIdentifier each, Language language) {
    return CITATIONS.reference(act, each, language).title();
  }
}
