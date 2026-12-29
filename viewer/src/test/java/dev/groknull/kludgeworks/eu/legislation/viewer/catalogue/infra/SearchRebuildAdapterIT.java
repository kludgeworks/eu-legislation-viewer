// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import dev.groknull.kludgeworks.eu.legislation.viewer.cellar.Sparql;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Tests when the first check of the search index starts, on the real store. The store of this test
 * starts with no act in the index.
 */
@Kind.AdapterIT
@TestPropertySource(
    properties = {
      "viewer.catalogue.search.start-when-empty=true",
      "viewer.catalogue.search.start-delay=1d"
    })
class SearchRebuildAdapterIT {
  @Autowired SearchRebuild job;
  @Autowired JdbcTemplate database;
  @MockitoBean Sparql cellar;

  /**
   * The check at the start asks Cellar for its extracts. The mock gives none, so the build stages
   * no act and publishes nothing.
   */
  @Test
  void anEmptyIndexStartsItsBuildAtTheStartAndAnIndexWithActsKeepsTheDelay() throws Exception {
    verify(cellar, timeout(Duration.ofSeconds(30).toMillis()).atLeastOnce())
        .copyCsv(anyString(), any());
    assertThat(job.firstCheck()).isZero();

    database.update(
        "insert into catalogue_search_work (celex, citation_count) values ('32015R1998', 0)");

    assertThat(job.firstCheck()).isEqualTo(Duration.ofDays(1));
  }
}
