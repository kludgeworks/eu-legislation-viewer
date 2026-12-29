// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import org.jmolecules.event.annotation.DomainEvent;
import org.springframework.modulith.events.Externalized;

/**
 * What other acts do to a held act changed in Cellar, for example because a new amending act or
 * corrigendum names it. The catalogue stored the act's amendments and dates anew. No text changes:
 * the divergences, its pending and prospective amendments, are worked out from the catalogue when
 * they are read, so they are correct at once.
 *
 * <p>It is broadcast to every instance on the {@code amendments} stream. Each instance then forgets
 * what it worked out from the old amendments.
 *
 * @param act the act
 */
@DomainEvent
@Externalized("amendments")
public record AmendmentsUpdated(ActIdentifier act) {}
