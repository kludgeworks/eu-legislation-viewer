// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ConsecutiveTextsBuilt;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Inclusions;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Timeline;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.testing.Kind;
import java.io.StringReader;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import javax.xml.transform.stream.StreamSource;
import net.sf.saxon.s9api.QName;
import net.sf.saxon.s9api.SaxonApiException;
import net.sf.saxon.s9api.XdmAtomicValue;
import net.sf.saxon.s9api.XdmDestination;
import net.sf.saxon.s9api.XdmNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.events.core.EventPublicationRegistry;
import org.springframework.modulith.test.Scenario;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Tests comparisons through the module's API. The texts are stored by the content module, and the
 * comparisons are kept in Postgres in a container. The context has the module comparison and the
 * modules that it uses. The texts are the consolidations of 2015/1998 of 1 January, 22 March and 1
 * October 2026, and of 692/2008 of 31 July 2008, 19 June 2011 and 4 June 2012.
 */
@Kind.ModuleIT(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class ComparisonsModuleIT {
  static final String ORIGINAL = "32015R1998";
  static final String JANUARY = "02015R1998-20260101";
  static final String MARCH = "02015R1998-20260322";
  static final String OCTOBER = "02015R1998-20261001";
  private static final String JULY_2008 = "02008R0692-20080731";
  private static final String JUNE_2011 = "02008R0692-20110619";
  private static final String JUNE_2012 = "02008R0692-20120604";
  private static final Duration MINUTE = Duration.ofMinutes(1);

  @Autowired Comparisons comparisons;
  @Autowired Attributions attributions;
  @Autowired Content content;
  @Autowired Histories histories;
  @Autowired JdbcClient jdbc;
  @Autowired TransactionTemplate transaction;
  @Autowired EventPublicationRegistry publications;

  @Test
  void worksOutAComparisonTheFirstTimeAndKeepsIt() {
    var march = store(content, MARCH);
    var october = store(content, OCTOBER);

    var worked = comparisons.between(march, october).orElseThrow();

    assertThat(worked.differences()).hasSize(6);
    assertThat(kept(jdbc, march, october)).isOne();
    assertThat(comparisons.between(march, october)).hasValue(worked);
    assertThat(kept(jdbc, march, october)).isOne();
  }

  @Test
  void worksOutTheComparisonOfConsecutiveTextsBuiltAheadOfAReader(Scenario scenario) {
    var january = store(content, JANUARY);
    var march = store(content, MARCH);

    publish(scenario, new ConsecutiveTextsBuilt(january, march))
        .andWaitForStateChange(() -> kept(jdbc, january, march), count -> count == 1)
        .andVerify(count -> assertThat(count).isOne());
  }

  @Test
  void worksOutAgainAComparisonThatOtherRulesWorkedOut() {
    var march = store(content, MARCH);
    var october = store(content, OCTOBER);
    var worked = comparisons.between(march, october).orElseThrow();
    jdbc.sql("update text_comparison set differ_version = 'older' where to_text = ?")
        .param(october.value())
        .update();

    assertThat(comparisons.between(march, october)).hasValue(worked);
    assertThat(
            jdbc.sql("select differ_version from text_comparison where to_text = ?")
                .param(october.value())
                .query(String.class)
                .single())
        .isNotEqualTo("older");
  }

  @Test
  void removesTheComparisonsOfATextThatIsReplaced(Scenario scenario) {
    var march = store(content, MARCH);
    var october = store(content, OCTOBER);
    assertThat(comparisons.between(march, october)).isPresent();
    // The text of October is stored again, as another text
    Supplier<TextId> replace =
        () ->
            content.store(
                OCTOBER, Language.ENG, "test", LegalTexts.sample("06.02.1/" + JANUARY + ".xml"));

    quiet();
    scenario
        .stimulate(replace)
        .andWaitAtMost(MINUTE)
        .andWaitForStateChange(() -> kept(jdbc, march, october), count -> count == 0)
        .andVerify((count, replaced) -> assertThat(replaced).isNotEqualTo(october));
  }

  @Test
  void removesAComparisonKeptAfterOneOfItsTextsIsGone(Scenario scenario) {
    var march = store(content, MARCH);
    var october = store(content, OCTOBER);
    assertThat(comparisons.between(march, october)).isPresent();
    // As if October were replaced while the comparison was worked out, before it was kept
    jdbc.sql("delete from text where id = ?").param(october.value()).update();

    publish(scenario, new ComparisonKept(march, october))
        .andWaitForStateChange(() -> kept(jdbc, march, october), count -> count == 0)
        .andVerify(count -> assertThat(count).isZero());
  }

  @Test
  void hasNoComparisonOfATextNotStored() {
    var march = store(content, MARCH);
    var none = new TextId(-1);

    assertThat(comparisons.between(march, none)).isEmpty();
    assertThat(kept(jdbc, march, none)).isZero();
  }

  @Test
  void keepsAnAnnexInsertedWholeApartAndGivesItWholeByItself() throws SaxonApiException {
    var later = LegalTexts.sample("06.02.1/02018R2019-20250623.xml");
    var to = content.store("02018R2019-20250623", Language.ENG, "test", later);
    var from = content.store("02018R2019-without-anx", Language.ENG, "test", without(later, "anx"));

    var annex =
        comparisons.between(from, to).orElseThrow().differences().stream()
            .filter(each -> each.eId().equals("anx"))
            .findFirst()
            .orElseThrow();
    var whole = comparisons.difference(from, to, new DifferenceId(false, "anx")).orElseThrow();

    // The comparison has its opening and size, and the annex is a row of its own
    assertThat(annex.annexInserted()).isTrue();
    assertThat(annex.shown().children()).extracting(Element::name).doesNotContain("occurrence");
    assertThat(annex.whole()).isEqualTo(Difference.Whole.of(whole.shown()));
    assertThat(annex.size().words()).isPositive();
    assertThat(whole.whole()).isNull();
    assertThat(whole.shown().children()).extracting(Element::name).contains("occurrence");
    assertThat(
            jdbc.sql(
                    "select count(*) from text_comparison_whole where from_text = ? and to_text ="
                        + " ?")
                .param(from.value())
                .param(to.value())
                .query(Long.class)
                .single())
        .isOne();
    assertThat(comparisons.difference(from, to, new DifferenceId(false, "art_1"))).isEmpty();
  }

  @Test
  void worksOutAComparisonOnceWhenItIsAskedForAgainMeanwhile() throws Exception {
    var march = store(content, MARCH);
    var october = store(content, OCTOBER);
    // Another test can have kept it.
    jdbc.sql("delete from text_comparison where from_text = ? and to_text = ?")
        .params(march.value(), october.value())
        .update();
    quiet();
    var locked = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    // A lock on the stored texts holds the read of the first working out.
    var lock =
        CompletableFuture.runAsync(() ->
            transaction.executeWithoutResult(status -> {
              jdbc.sql("lock table text in access exclusive mode").update();
              locked.countDown();
              await().atMost(MINUTE).until(() -> release.getCount() == 0);
            }));
    locked.await();
    var first = CompletableFuture.supplyAsync(() -> comparisons.between(march, october));
    await().atMost(MINUTE).until(this::aReadWaitsForALock);
    var second = new CompletableFuture<Optional<Comparison>>();
    var asker =
        Thread.ofPlatform().start(() -> second.complete(comparisons.between(march, october)));
    await().atMost(MINUTE).until(() -> asker.getState() == Thread.State.WAITING);

    release.countDown();

    lock.get(1, TimeUnit.MINUTES);
    // A second working out would give a comparison of its own.
    assertThat(second.get(1, TimeUnit.MINUTES))
        .containsSame(first.get(1, TimeUnit.MINUTES).orElseThrow());
  }

  @Test
  void readsTheTablesOfEachStepWithoutTheWholeComparisons() {
    var act = RecordedActs.act(new ActIdentifier(ORIGINAL));
    var january = store(content, JANUARY);
    var march = store(content, MARCH);
    var october = store(content, OCTOBER);
    assertThat(comparisons.between(january, march)).isPresent();
    assertThat(comparisons.between(march, october)).isPresent();
    var versions = versions(act, Map.of(JANUARY, january, MARCH, march, OCTOBER, october));
    try {
      // The kept comparisons can no longer be read whole. Their tables are kept apart.
      jdbc.sql("update text_comparison set kept = convert_to('{', 'UTF8') where to_text in (?, ?)")
          .params(march.value(), october.value())
          .update();

      var steps =
          comparisons.tableSteps(
              versions.timeline(),
              versions.preparation().texts(),
              version(act, JANUARY),
              version(act, OCTOBER));

      assertThat(steps)
          .extracting(step -> step.from().celex(), step -> step.to().celex())
          .containsExactly(tuple(JANUARY, MARCH), tuple(MARCH, OCTOBER));
    } finally {
      jdbc.sql("delete from text_comparison where to_text in (?, ?)")
          .params(march.value(), october.value())
          .update();
    }
  }

  @Test
  void namesTheActsOfEachDifferenceAndTheTextWhereAnUnnamedChangeFirstAppears() {
    var act = RecordedActs.act(new ActIdentifier("32008R0692"));
    var ready = new LinkedHashMap<String, TextId>();
    for (var celex : List.of(JULY_2008, JUNE_2011, JUNE_2012)) {
      ready.put(celex, store(content, celex));
    }

    var compared =
        attributions
            .of(act, versions(act, ready), version(act, JULY_2008), version(act, JUNE_2012), null)
            .orElseThrow();

    for (var difference : compared.comparison().differences()) {
      assertThat(compared.of(difference).difference()).isEqualTo(difference);
    }
    var named = at(compared, "art_4/par_7").made();
    assertThat(named.attribution().acts()).containsExactly(new ActIdentifier("32012R0459"));
    assertThat(named.appeared()).isNull();
    var unnamed = at(compared, "anx/anx_XIII/pnt_3/pnt_3.4").made();
    assertThat(unnamed.attribution().acts()).isEmpty();
    assertThat(Objects.requireNonNull(unnamed.appeared()).version().celex()).isEqualTo(JUNE_2011);
    assertThat(unnamed.appeared().consolidates()).containsExactly(new ActIdentifier("32011R0566"));
    assertThat(
            Objects.requireNonNull(at(compared, "anx/anx_XV/app_1/pnt_2/level_1").made().appeared())
                .version()
                .celex())
        .isEqualTo(JUNE_2012);
    assertThat(compared.each()).extracting(each -> each.made().notApplying()).containsOnlyNulls();
  }

  @Test
  void findsNothingWhileATextIsNotBuilt() {
    var act = RecordedActs.act(new ActIdentifier(ORIGINAL));
    var ready = Map.of(MARCH, store(content, MARCH));

    assertThat(
            attributions.of(
                act, versions(act, ready), version(act, MARCH), version(act, OCTOBER), null))
        .isEmpty();
  }

  /** Returns {@code text} without its occurrence {@code eId}. */
  private static XdmNode without(XdmNode text, String eId) throws SaxonApiException {
    var xslt =
        """
        <xsl:stylesheet version="3.0" xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
            xmlns:lt="https://kludgeworks.groknull.dev/ns/legal-text/1">
          <xsl:param name="eId"/>
          <xsl:mode on-no-match="shallow-copy"/>
          <xsl:template match="lt:occurrence[@eId = $eId]"/>
        </xsl:stylesheet>
        """;
    var transformer =
        LegalTexts.SAXON
            .newXsltCompiler()
            .compile(new StreamSource(new StringReader(xslt)))
            .load30();
    transformer.setStylesheetParameters(Map.of(new QName("eId"), new XdmAtomicValue(eId)));
    var result = new XdmDestination();
    transformer.applyTemplates(text, result);
    return result.getXdmNode();
  }

  /**
   * Publishes {@code event} once the work of the events before is done, so that the state that the
   * test waits for is new.
   */
  private Scenario.When<Void> publish(Scenario scenario, Object event) {
    quiet();
    return scenario.publish(event).andWaitAtMost(MINUTE);
  }

  /** Returns the difference at {@code eId} of {@code compared}, with who made it. */
  private static Attributed at(Attributions.Compared compared, String eId) {
    return compared.each().stream()
        .filter(each -> each.difference().eId().equals(eId))
        .findFirst()
        .orElseThrow();
  }

  /** Whether a session of the database waits for a lock that another one holds. */
  private boolean aReadWaitsForALock() {
    return jdbc.sql("select exists (select from pg_stat_activity where wait_event_type = 'Lock')")
        .query(Boolean.class)
        .single();
  }

  /** Waits until the work of the events published before is done. */
  private void quiet() {
    await().atMost(MINUTE).until(() -> publications.findIncompletePublications().isEmpty());
  }

  /** The versions of 2015/1998 in English, with the text of each version in {@code ready}. */
  private Versions versions(Act act, Map<String, TextId> ready) {
    var timeline = english(act);
    var texts = new LinkedHashMap<Version, Text>();
    for (var version : timeline.versions()) {
      var text = ready.get(version.celex());
      texts.put(version, text == null ? new Text.Waiting(0) : new Text.Ready(text));
    }
    return new Versions(
        Language.ENG,
        timeline,
        new Preparation(
            act.id(),
            Language.ENG,
            Instant.parse("2026-11-06T08:00:00Z"),
            null,
            texts,
            List.of(),
            0),
        Inclusions.listed(timeline));
  }

  /** The versions of {@code act} in English. */
  private Timeline english(Act act) {
    var all = act.timeline();
    return histories
        .versions(act, Language.ENG, all.first().date(), all.latest().date(), null, Map.of())
        .orElseThrow()
        .timeline();
  }

  private Version version(Act act, String celex) {
    return english(act).versions().stream()
        .filter(each -> each.celex().equals(celex))
        .findFirst()
        .orElseThrow();
  }

  /** Stores the sample text {@code celex} of the converter in English, under its CELEX. */
  static TextId store(Content content, String celex) {
    var file = "/" + celex + ".xml";
    var sample = LegalTexts.samples().filter(each -> each.endsWith(file)).findFirst().orElseThrow();
    return content.store(celex, Language.ENG, "test", LegalTexts.sample(sample));
  }

  /** Returns the number of kept comparisons of {@code from} with {@code to}: 0 or 1. */
  static long kept(JdbcClient jdbc, TextId from, TextId to) {
    return jdbc.sql("select count(*) from text_comparison where from_text = ? and to_text = ?")
        .param(from.value())
        .param(to.value())
        .query(Long.class)
        .single();
  }
}
