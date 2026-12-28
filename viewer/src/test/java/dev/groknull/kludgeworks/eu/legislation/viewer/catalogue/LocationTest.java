// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location.Found;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.PlacesOfAText;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Tests how Cellar's locations of amendments are found among the occurrences of a text. The
 * location codes come from Cellar's annotations on 648/2012 (EMIR) and 2015/1998. The eIds come
 * from the texts of their consolidations.
 */
class LocationTest {
  private static final PlacesOfAText PLACES = CatalogueServices.get(PlacesOfAText.class);

  static final List<String> EMIR =
      List.of(
          "tis_I",
          "art_1",
          "art_1/par_4",
          "art_1/par_4/pnt_c",
          "art_1/par_4/pnt_c/pnt_v",
          "art_11",
          "art_11/par_5",
          "art_11/par_15",
          "art_11/par_15/sub_1",
          "art_11/par_15/sub_1/pnt_a",
          "art_81",
          "art_81/par_3",
          "art_81/par_3/sub_1",
          "art_81/par_3/sub_1/pnt_r",
          "art_89",
          "art_89/par_1",
          "art_89/par_1/sub_1",
          "art_89/par_5a",
          "anx_I",
          "anx_I/level_1",
          "anx_I/level_1/pnt_I",
          "anx_I/level_1/pnt_I/pnt_i",
          "anx_I/level_1/pnt_II",
          "anx_I/level_1/pnt_II/pnt_i");

  static final List<String> AVSEC =
      List.of(
          "anx",
          "anx/pnt_6.3.1.4",
          "anx/pnt_8.1.2.3",
          "anx/pnt_8.1.2.3/pnt_c",
          "anx/pnt_11.3.2",
          "anx/pnt_11.3.3",
          "anx/pnt_11.3.4",
          "anx/pnt_11.3.5",
          "anx/pnt_12.4.2",
          "anx/pnt_12.4.2/pnt_12.4.2.4",
          "anx/level_ATTACHMENT-5-A");

  /** The eIds are from 2018/1862, 692/2008 and 923/2012. */
  static final List<String> OTHERS =
      List.of(
          "cpt_IXa",
          "art_2",
          "art_2/pnt_90",
          "art_2/pnt_90/pnt_a",
          "art_9",
          "art_9/unp_1",
          "art_9/unp_1/pnt_1",
          "art_9/unp_1/pnt_4",
          "anx",
          "anx/anx_I",
          "anx/anx_I/app_3",
          "anx/anx_I/app_3/pnt_3.2.15.1",
          "anx/anx_IIIA",
          "anx/anx_IIIA/pnt_2.1",
          "anx/level_1",
          "anx/level_SECTION-1",
          "anx/pnt_SERA.5005",
          "anx/pnt_SERA.5005/pnt_c",
          "anx/pnt_3",
          "anx/level_CHAPTER-3");

  /** The eIds are from 2016/399, which has more than one annex. */
  static final List<String> BORDERS = List.of("anx_III", "anx_III/level_PART-D", "anx_V");

  /** The eIds are from the text of Directive 2013/36 of 17 January 2025. */
  static final List<String> TITLES =
      List.of("tis_III", "tis_III/cpt_2", "tis_IV", "tis_V", "tis_V/cpt_1");

  static final List<String> CHAPTERS =
      List.of("anx", "anx/pnt_3", "anx/pnt_3.0.1", "anx/pnt_6", "anx/pnt_6.8.1.6");

  private static final Map<String, List<String>> TEXTS =
      Map.of(
          "EMIR", EMIR,
          "AVSEC", AVSEC,
          "OTHERS", OTHERS,
          "BORDERS", BORDERS,
          "TITLES", TITLES,
          "CHAPTERS", CHAPTERS);

  @ParameterizedTest(name = "{0} in {1}")
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          AR 89 PA 1 ALN 1                     | EMIR     | art_89/par_1/sub_1           | false
          AR 1 PA 4 PO (c) PT (v)              | EMIR     | art_1/par_4/pnt_c/pnt_v      | false
          AR 81 PA 3 PTA (r)                   | EMIR     | art_81/par_3/sub_1/pnt_r     | false
          AN I SCT I PTA (i)                   | EMIR     | anx_I/level_1/pnt_I/pnt_i    | false
          AR 11.5                              | EMIR     | art_11/par_5                 | false
          AR 89 .5BI                           | EMIR     | art_89/par_5a                | false
          AR 89 PA 5a                          | EMIR     | art_89/par_5a                | false
          DU 1                                 | EMIR     |                              |
          AN PO 8.1.2.3 PTA (c)                | AVSEC    | anx/pnt_8.1.2.3/pnt_c        | false
          AN CHA 5 APP 5-A                     | AVSEC    | anx/level_ATTACHMENT-5-A     | false
          AN PO 12.4.2.4                       | AVSEC    | anx/pnt_12.4.2/pnt_12.4.2.4  | false
          TIS IV                               | TITLES   | tis_IV                       | false
          AN CHA 3 TXT                         | CHAPTERS | anx/pnt_3                    | true
          AN CHA 6 PO 6.8.1.6                  | CHAPTERS | anx/pnt_6.8.1.6              | false
          CHA IXa                              | OTHERS   | cpt_IXa                      | false
          CHA IXA                              | OTHERS   | cpt_IXa                      | false
          AN IIIA PO 2.1                       | OTHERS   | anx/anx_IIIA/pnt_2.1         | false
          AN PO SERA.5005 PO C)                | OTHERS   | anx/pnt_SERA.5005/pnt_c      | false
          AN I APP 3 PO 3.2.15.1               | OTHERS   | anx/anx_I/app_3/pnt_3.2.15.1 | false
          AN III P D                           | BORDERS  | anx_III/level_PART-D         | false
          AN III PRT D                         | BORDERS  | anx_III/level_PART-D         | false
          AN SECTION 1                         | OTHERS   | anx/level_SECTION-1          | false
          AN CHA 3                             | OTHERS   | anx/pnt_3                    | false
          AR 2 PA 90 PO (a)                    | OTHERS   | art_2/pnt_90/pnt_a           | false
          AR 9 PA 1 PO 4                       | OTHERS   | art_9/unp_1/pnt_4            | true
          AN PO SERA.5005 TABL S5-1 FOOTNOTE 2 | OTHERS   | anx/pnt_SERA.5005            | true
          """)
  void findsAPlaceAmongTheOccurrencesOfAText(
      String code, String text, @Nullable String eId, @Nullable Boolean holds) {
    assertThat(
            PLACES.in(
                new Location(code), TextOccurrences.of(Objects.requireNonNull(TEXTS.get(text)))))
        .isEqualTo(found(eId, holds));
  }

  @ParameterizedTest(name = "{0} in {1}")
  @CsvSource(
      delimiter = '|',
      textBlock =
          """
          AN I SCT I PTA (j) | EMIR | anx_I/level_1/pnt_I | true
          AR 89 PA 1 ALN 1   | EMIR | art_89/par_1/sub_1  | false
          DU 1               | EMIR |                     |
          """)
  void findsTheOccurrenceAroundAPlace(
      String code, String text, @Nullable String eId, @Nullable Boolean holds) {
    assertThat(
            PLACES.around(
                new Location(code), TextOccurrences.of(Objects.requireNonNull(TEXTS.get(text)))))
        .isEqualTo(found(eId, holds));
  }

  @Test
  void dropsTheUrisOfCellarsCodes() {
    assertThat(
            Location.parse(
                "{AR|http://publications.europa.eu/resource/authority/fd_370/AR} 81"
                    + " {PA|http://publications.europa.eu/resource/authority/fd_370/PA} 3"))
        .isEqualTo(new Location("AR 81 PA 3"));
  }

  private static Optional<Found> found(@Nullable String eId, @Nullable Boolean holds) {
    return eId == null
        ? Optional.empty()
        : Optional.of(new Found(List.of(eId), Boolean.TRUE.equals(holds)));
  }
}
