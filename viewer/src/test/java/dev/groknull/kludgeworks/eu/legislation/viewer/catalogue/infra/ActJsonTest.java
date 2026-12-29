// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDates;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Location;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Place;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ResourceType;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ActJsonTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "32015R1998",
        "32010R0185",
        "31976L0207",
        "32004R0917",
        "32013L0036",
        "32008R0767",
        "32018R1862",
        "32016R0679",
        "32020R1812",
        "32018R2019",
        "32004R0881",
        "32020R0466",
        "32023R2713",
        "32008R0295",
        "32013R1073",
        "32012D0827",
        "32020R0910",
        "32008R0692",
        "31993R0752",
        "32005R0920",
        "32005R0331",
        "32007R0318",
        "32002L0053",
        "32006R0958",
        "32010R0020",
        "32015D0435",
        "32017R0894",
        "32020D0348",
        "31973L0358",
        "22026A00184",
        "22021A0430(01)",
        "22002A1230(01)",
        "22014A0611(01)",
        "21999A1204(02)",
        "22005A0210(01)"
      })
  void aRecordedActComesBackEqual(String celex) {
    var act = RecordedActs.act(new ActIdentifier(celex));

    assertThat(ActJson.act(ActJson.toJson(act))).isEqualTo(act);
  }

  @Test
  void aSmallActHasThisDocument() {
    var id = new ActIdentifier("32015R0001");
    var other = new ActIdentifier("32016R0002");
    var day = LocalDate.of(2015, 1, 2);
    var act =
        new Act(
            id,
            null,
            new ResourceType("REG"),
            Map.of(Language.FRA, "Règlement", Language.ENG, "Regulation"),
            day,
            true,
            null,
            List.of(),
            new Timeline(
                List.of(
                    Version.original(
                        day,
                        id,
                        Set.of(Language.FRA, Language.ENG),
                        Map.of(
                            Language.ENG,
                            new Version.Formex(null, Instant.parse("2024-03-04T05:06:07Z")))))),
            new ActDates(
                id,
                List.of(
                    new ActDate(
                        null,
                        ActDate.Kind.APPLICATION,
                        true,
                        new ActDate.Clause(
                            ActDate.Anchor.PUBLICATION,
                            20,
                            List.of(new ActDate.Provision(ActDate.Provision.Type.ARTICLE, "2")),
                            List.of(other),
                            List.of(),
                            "DATPUB +20 V ART 2"))),
                Map.of()),
            List.of(
                new Amendment(
                    other,
                    new Location("AR 2"),
                    new Place("article 2"),
                    Amendment.Role.REPLACEMENT,
                    day,
                    null,
                    Set.of())),
            Map.of(
                id,
                new Publication(
                    new Eli("reg/2015/1"), Map.of(), new Publication.Journal("L", null, 1, day))));
    var expected =
        """
        {"celex":"32015R0001","eli":null,"type":"REG",
        "titles":{"ENG":"Regulation","FRA":"Règlement"},
        "dateOfDocument":"2015-01-02","inForce":true,"endOfValidity":null,"repealedBy":[],
        "versions":[{"kind":"ORIGINAL","date":"2015-01-02","celex":"32015R0001",
        "interim":false,"integrates":[],"languages":["ENG","FRA"],
        "formex":{"ENG":{"fixity":null,"modified":"2024-03-04T05:06:07Z"}}}],
        "dates":[{"date":null,"kind":"APPLICATION","forPart":true,"provisional":false,
        "source":"CELLAR","clause":{"from":"PUBLICATION","days":20,"provisions":["ARTICLE 2"],
        "amendedBy":["32016R0002"],"setBy":[],"text":"DATPUB +20 V ART 2"}}],
        "amendingDates":{},
        "amendments":[{"act":"32016R0002","location":"AR 2","place":"article 2",
        "role":"REPLACEMENT","from":"2015-01-02","until":null,"languages":[]}],
        "publications":{"32015R0001":{"eli":"reg/2015/1","titles":{},
        "journal":{"series":"L","number":null,"issue":1,"published":"2015-01-02"}}}}
        """
            .replace("\n", "");

    assertThat(ActJson.toJson(act)).isEqualTo(expected);
    assertThat(ActJson.act(expected)).isEqualTo(act);
  }
}
