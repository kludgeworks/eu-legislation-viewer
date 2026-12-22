// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.util.Map;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * How a page or an answer cites the acts that it names, made before the page or the answer is built
 * ({@link Citations#of}). A view or a model only looks the citations up.
 *
 * @param references how the act cites each act, and where each act was published ({@link
 *     Citations#reference})
 * @param plain how each act is cited by its number alone ({@link Citations#cited(ActIdentifier)})
 */
@ValueObject
public record CitedActs(
    Map<ActIdentifier, History.Reference> references, Map<ActIdentifier, String> plain) {

  public CitedActs {
    references = Map.copyOf(references);
    plain = Map.copyOf(plain);
  }

  /** Returns how the act cites {@code each} ({@link Citations#cited(Act, ActIdentifier)}). */
  public String cite(ActIdentifier each) {
    return reference(each).cited();
  }

  /** Returns how the act cites {@code each}, and where {@code each} was published. */
  public History.Reference reference(ActIdentifier each) {
    var found = references.get(each);
    if (found == null) {
      throw new IllegalArgumentException(each + " is not one of the acts that the act names");
    }
    return found;
  }

  /** Returns how {@code each} is cited by its number alone. */
  public String plain(ActIdentifier each) {
    var found = plain.get(each);
    if (found == null) {
      throw new IllegalArgumentException(each + " is not one of the acts that the act names");
    }
    return found;
  }
}
