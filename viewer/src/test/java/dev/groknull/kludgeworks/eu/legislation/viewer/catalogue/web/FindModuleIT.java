// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static org.assertj.core.api.Assertions.assertThat;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActSource;
import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.Sparql;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Tests Find on the real search index. 2015/1998 names Implementing Regulation (EU) 2015/1998 and
 * Regulation (EC) No 2015/98: Find goes to the first, by the rule a-citation-goes-to-one-act. The
 * index has the two acts with their real CELEX numbers, ELIs, resource types and English titles.
 */
@Kind.ModuleIT
@AutoConfigureMockMvc
@Import(RecordedActSource.class)
class FindModuleIT {
  @Autowired MockMvcTester mvc;
  @Autowired JdbcTemplate database;
  @MockitoBean Sparql cellar;

  @Test
  void goesToTheFirstActThatACitationNames() {
    database.update("update catalogue_search_rebuild set completed_at=now()");
    index(
        "32015R1998",
        "reg_impl/2015/1998",
        "REG_IMPL",
        "Commission Implementing Regulation (EU) 2015/1998 of 5 November 2015 laying down detailed"
            + " measures for the implementation of the common basic standards on aviation security"
            + " (Text with EEA relevance)");
    index(
        "31998R2015",
        "reg/1998/2015",
        "REG",
        "Commission Regulation (EC) No 2015/98 of 22 September 1998 amending Regulation (EC) No"
            + " 1667/98 increasing to 108 187 tonnes the quantity of barley held by the Swedish"
            + " intervention agency for which a standing invitation to tender for export has been"
            + " opened");

    assertThat(mvc.get().uri("/").param("q", "2015/1998"))
        .hasStatus(HttpStatus.SEE_OTHER)
        .hasRedirectedUrl("/eli/reg_impl/2015/1998/eng");
  }

  private void index(String celex, String eli, String type, String title) {
    database.update("delete from catalogue_search_work where celex = ?::act_identifier", celex);
    database.update(
        "insert into catalogue_search_work (celex, eli, resource_type, citation_count)"
            + " values (?::act_identifier, ?, ?, 0)",
        celex,
        "http://data.europa.eu/eli/" + eli + "/oj",
        "http://publications.europa.eu/resource/authority/resource-type/" + type);
    database.update(
        "insert into catalogue_search_expression values"
            + " (?::act_identifier, 'ENG', ?, ?, '{}', to_tsvector('english', ?))",
        celex,
        title,
        title,
        title);
  }
}
