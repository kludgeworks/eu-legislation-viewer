// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.comparison;

import dev.kludgeworks.eulaw.catalogue.ProvisionId;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The identity of a difference in a comparison: its side and its eId. A deleted difference is at
 * its eId in the earlier text. Each other difference is at its eId in the later text. A text has an
 * eId once, so no two differences of a comparison have the same identity.
 *
 * <p>The eId alone does not identify a difference. The later text can keep a deleted occurrence,
 * and have a live occurrence with the same eId after it. For example, the text of 1 January 2026 of
 * 2015/1998 keeps point 6.1.3, deleted by 2019/103, before the point 6.1.3 that 2022/1174 inserted.
 * The comparison of the text of 15 November 2015 with it has two differences at anx/pnt_6.1.3: the
 * deleted point and the inserted point.
 *
 * @param deleted whether the difference is a deleted occurrence, at its eId in the earlier text
 * @param eId the eId of the occurrence
 */
@ValueObject
public record DifferenceId(boolean deleted, String eId) {

  /**
   * The segment before the eId in the path of a deleted difference. No eId starts with it: the
   * first segment of an eId is the abbreviation of a kind of subdivision, such as art, anx or pnt.
   */
  private static final String DELETED = ProvisionId.DELETED;

  /** Returns the identity of {@code difference}. */
  public static DifferenceId of(Difference difference) {
    return new DifferenceId(difference.kind() == Difference.Kind.DELETED, difference.eId());
  }

  /**
   * Returns the identity that {@code path} names ({@link #path}). For example, {@code
   * deleted/anx/pnt_6.1.3} names the deleted point 6.1.3, and {@code anx/pnt_6.1.3} the point 6.1.3
   * of the later text.
   */
  public static DifferenceId ofPath(String path) {
    return path.startsWith(DELETED + "/")
        ? new DifferenceId(true, path.substring(DELETED.length() + 1))
        : new DifferenceId(false, path);
  }

  /**
   * Returns the path of the difference under its comparison: its eId, after {@code deleted/} for a
   * deleted difference.
   */
  public String path() {
    return deleted ? DELETED + "/" + eId : eId;
  }

  /** Returns whether {@code difference} has this identity. */
  public boolean identifies(Difference difference) {
    return equals(of(difference));
  }
}
