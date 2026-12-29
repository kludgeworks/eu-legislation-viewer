// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonsModuleIT.kept;
import static dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparisonsModuleIT.store;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ConsecutiveTextsBuilt;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Tests that comparisons asked for all at once are all worked out, with fewer connections than
 * comparisons. An act whose texts are all converted already asks for the comparison of each pair of
 * consecutive texts at the same time. The pool has 2 connections, and gives up on a connection
 * after 5 seconds.
 */
@Kind.ModuleIT(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(
    properties = {
      "spring.datasource.hikari.maximum-pool-size=2",
      "spring.datasource.hikari.connection-timeout=5000"
    })
class ComparisonsBurstModuleIT {
  @Autowired Content content;
  @Autowired ApplicationEventPublisher events;
  @Autowired TransactionTemplate transaction;
  @Autowired JdbcClient jdbc;
  @Autowired StringRedisTemplate valkey;

  @Test
  void worksOutEveryComparisonAskedForAtOnceWithFewerConnections() {
    var texts =
        List.of(
            store(content, ComparisonsModuleIT.JANUARY),
            store(content, ComparisonsModuleIT.MARCH),
            store(content, ComparisonsModuleIT.OCTOBER));
    var pairs =
        texts.stream()
            .flatMap(
                from -> texts.stream().filter(to -> !to.equals(from)).map(to -> List.of(from, to)))
            .toList();

    transaction.executeWithoutResult(status ->
        pairs.forEach(
            pair -> events.publishEvent(new ConsecutiveTextsBuilt(pair.getFirst(), pair.get(1)))));

    await()
        .atMost(Duration.ofSeconds(30))
        .until(
            () -> pairs.stream().allMatch(pair -> kept(valkey, pair.getFirst(), pair.get(1)) == 1));
    await()
        .atMost(Duration.ofSeconds(10))
        .untilAsserted(() ->
            assertThat(
                    jdbc.sql(
                            "select count(*) from event_publication where completion_date is"
                                + " null")
                        .query(Long.class)
                        .single())
                .isZero());
  }
}
