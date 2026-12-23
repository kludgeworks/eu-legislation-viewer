// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import org.jmolecules.ddd.annotation.ValueObject;

/**
 * The identity of a provision that has a history ({@link ProvisionHistory}) in a text: a provision
 * of the text, a deleted provision that the text keeps, or the title of the act.
 *
 * <p>The eId alone does not identify a provision. The text can keep a deleted provision, and have a
 * live provision with the same eId after it. For example, the text of 2015/1998 of 22 March 2026
 * keeps point 6.1.3 of its annex, deleted by 2019/103, before the point 6.1.3 that 2022/1174
 * inserted. Each of the two has its own history.
 *
 * <p>Its path names it in an address: the eId of a provision of the text, {@code deleted/} and the
 * eId of a deleted provision, or {@code title}. The address of a deleted difference of a comparison
 * has the same form. No eId starts with {@code deleted} or is {@code title}: the first segment of
 * an eId is the abbreviation of a kind of subdivision, such as art, anx or tis.
 */
@ValueObject
public sealed interface ProvisionId {

  /** The segment before the eId in the path of a deleted provision. */
  String DELETED = "deleted";

  /** The path of the title. */
  String TITLE = "title";

  /** Returns the path of the provision. For example, {@code deleted/art_2}. */
  String path();

  /**
   * Returns the provision that {@code path} names ({@link #path}). For example, {@code
   * deleted/anx/pnt_6.1.3} names the deleted point 6.1.3, {@code anx/pnt_6.1.3} the point 6.1.3 of
   * the text, and {@code title} the title of the act.
   */
  static ProvisionId ofPath(String path) {
    if (path.equals(TITLE)) {
      return new Title();
    }
    return path.startsWith(DELETED + "/")
        ? new Deleted(path.substring(DELETED.length() + 1))
        : new Occurrence(path);
  }

  /**
   * A provision of the text: an occurrence that is not a deleted provision.
   *
   * @param eId the eId of the occurrence. For example, {@code art_6/par_2}.
   */
  @ValueObject
  record Occurrence(String eId) implements ProvisionId {
    @Override
    public String path() {
      return eId;
    }
  }

  /**
   * A deleted provision that the text keeps, as a kept deletion of its act.
   *
   * @param eId the eId of the deleted occurrence. For example, {@code art_2}.
   */
  @ValueObject
  record Deleted(String eId) implements ProvisionId {
    @Override
    public String path() {
      return DELETED + "/" + eId;
    }
  }

  /** The title of the act. */
  @ValueObject
  record Title() implements ProvisionId {
    @Override
    public String path() {
      return TITLE;
    }
  }
}
