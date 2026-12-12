// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.groknull.kludgeworks.eu.legislation.viewer.TestcontainersConfiguration;
import dev.groknull.kludgeworks.eu.legislation.viewer.broadcast.Broadcast;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PreparationChanged;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TextTags;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.infra.RecordedActs;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPages;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActText;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Content;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Tests the place The act, from the whole app on the recorded acts of Cellar and the converter's
 * texts of them, stored in Postgres in a container. The catalogue gives the recorded acts, and the
 * texts are stored as ready ({@code Acts} and {@code Texts} mocked). The numbers come from the read
 * model.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TheActPageTests {
  private static final Language ENGLISH = Language.ENG;
  private static final ActIdentifier AVSEC = new ActIdentifier("32015R1998");
  private static final ActIdentifier GDPR = new ActIdentifier("32016R0679");
  private static final ActIdentifier SIS = new ActIdentifier("32018R1862");
  private static final ActIdentifier FEBRUARY_2026 = new ActIdentifier("32026R0449");
  private static final ActIdentifier FEBRUARY_2021 = new ActIdentifier("32021R0255");
  private static final ActIdentifier EVENT = new ActIdentifier("32019R0413");
  private static final String AFTER_2026_449 = "/eli/reg_impl/2015/1998/eng/after/32026R0449";
  private static final Duration WAIT = Duration.ofSeconds(30);

  /** A CELEX number, an ELI path or the name of a stored text: an identifier of the data. */
  private static final Pattern IDENTIFIER =
      Pattern.compile("\\b[0-9]{5}[A-Z]{1,2}[0-9]{4}\\b|\\b[0-9]{5}[A-Z][0-9]{4}-[0-9]{8}\\b|eli/");

  @Autowired MockMvcTester mvc;
  @Autowired Content content;
  @Autowired ActPages pages;
  @Autowired ApplicationEventPublisher events;
  @MockitoBean Acts acts;
  @MockitoBean Texts texts;

  @Test
  void showsTheTextAfter2026_449WithItsChanges() throws UnsupportedEncodingException {
    prepared(AVSEC, "02015R1998-20260101", "02015R1998-20260322", "02015R1998-20261001");
    var page = pages.open(AVSEC, ENGLISH, new ActPages.Selection.After(FEBRUARY_2026), null);
    var text = pages.text(page).orElseThrow();

    var started = System.nanoTime();
    var html = page(AFTER_2026_449);
    // One measurement for the record, not a limit
    System.out.printf(
        java.util.Locale.ROOT,
        "The page of 2015/1998 after 2026/449: %d characters of HTML, %d ms%n",
        html.outerHtml().length(),
        java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));

    assertThat(html.select("h1.title").text()).isEqualTo(page.title());
    assertThat(html.select(".official a").attr("href")).isEqualTo(page.eurLex().toString());
    assertThat(html.select(".which .selected").text())
        .isEqualTo("After 2026/449. Applies from 22 March 2026.");
    var first = text.first().orElseThrow();
    assertThat(html.select(".which a.count").text()).isEqualTo("%d changes", page.count());
    assertThat(html.select(".which a.count").attr("href")).isEqualTo("#change-%d", first.number());
    assertThat(html.getElementById("change-" + first.number())).isNotNull();
    assertThat(html.select("[id^=change-]").eachAttr("id"))
        .containsExactlyElementsOf(
            text.signs().stream().map(sign -> "change-" + sign.number()).toList());
    assertThat(html.select(".act-sign:not(.other) .acts").eachText())
        .hasSize(page.count())
        .containsOnly("2026/449");
    var pointC = Objects.requireNonNull(html.getElementById("anx/pnt_8.1.2.3/pnt_c"));
    var sign = Objects.requireNonNull(pointC.selectFirst(".change-sign"));
    assertThat(sign.select(".acts").text()).isEqualTo("2026/449");
    assertThat(sign.select(".day").text()).isEqualTo("Applies from 1 October 2026");

    var lines = html.select(".act-acts .line");
    assertThat(lines.eachAttr("href"))
        .hasSize(page.amendingActs().size())
        .first()
        .isEqualTo("/eli/reg_impl/2015/1998/eng/adopted");
    assertThat(lines.select(".number").eachText())
        .containsExactlyElementsOf(
            page.amendingActs().stream().map(line -> line.reference().cited()).toList());
    assertThat(lines.select("[aria-current=page] .number").eachText()).containsExactly("2026/449");
    assertThat(lines.select("[aria-current=page]").attr("href")).isEqualTo(AFTER_2026_449);
    assertThat(lines.eachAttr("href"))
        .allSatisfy(href -> assertThat(ActAddress.parse(href, null, null)).isPresent());
    var event = lines.stream().filter(line -> line.text().startsWith("2019/413")).findFirst();
    assertThat(event)
        .hasValueSatisfying(line ->
            assertThat(line.select(".day").text()).isEqualTo("Applies from the day in Article 3."));

    var outline = html.select(".act-outline a.section");
    assertThat(outline).isNotEmpty();
    assertThat(outline.eachAttr("href"))
        .allSatisfy(href -> {
          assertThat(href).startsWith("#");
          assertThat(html.getElementById(href.substring(1))).as(href).isNotNull();
        });
    assertThat(html.select(".act-outline .changed")).isNotEmpty();
    assertThat(html.select(".act-languages a[aria-current=page]").attr("href"))
        .isEqualTo(AFTER_2026_449);
    assertThat(html.select(".act-languages a[hreflang=nl]").attr("href"))
        .isEqualTo("/eli/reg_impl/2015/1998/nld/after/32026R0449");
    assertNoIdentifierOfTheData(html);
  }

  @Test
  void opensPointCInAFragmentAndAtItsSign() throws UnsupportedEncodingException {
    prepared(AVSEC, "02015R1998-20260101", "02015R1998-20260322", "02015R1998-20261001");
    var html = page(AFTER_2026_449);
    var point = Objects.requireNonNull(html.getElementById("anx/pnt_8.1.2.3/pnt_c"));
    var sign = Objects.requireNonNull(point.selectFirst("a.act-sign"));
    assertThat(sign.attr("hx-get")).isEqualTo(AFTER_2026_449 + "/changes/anx/pnt_8.1.2.3/pnt_c");
    assertThat(sign.attr("aria-label")).isEqualTo("Open change by 2026/449");

    var open = fragment(sign.attr("hx-get"));
    assertThat(open.select(".summary").text())
        .isEqualTo(
            "2026/449 replaced point (c). Applies from 1 October 2026 · Article 2 of 2026/449");
    assertThat(open.select(".wording > div").eachText())
        .containsExactly(
            "Before (c) x-ray equipment;",
            "After (c) x-ray equipment applied in accordance with Attachment 6-J to the Annex to "
                + "Implementing Decision C(2015) 8005;");
    assertThat(open.select(".links a").eachText())
        .containsExactly("History of point (c)", "2026/449 on EUR-Lex", "Close");
    assertThat(open.select(".links a").get(1).attr("href"))
        .startsWith("https://eur-lex.europa.eu/");
    assertThat(open.select("[data-act-detail-close]").attr("href"))
        .isEqualTo("%s#%s", AFTER_2026_449, sign.id());
    assertThat(open.select(".wording [id]")).isEmpty();
    assertThat(page(sign.attr("href")).select(sign.attr("hx-target") + " .open-change").text())
        .isEqualTo(open.select(".open-change").text());
    assertThat(point.select(":scope > a.tag").attr("hx-get"))
        .isEqualTo(AFTER_2026_449 + "/history/anx/pnt_8.1.2.3/pnt_c");
    assertThat(html.select("[id='anx/pnt_8.1.2.3/pnt_d'] > a.tag")).isEmpty();
    assertThat(
            fragment(open.select(".links a").getFirst().attr("hx-get"))
                .select(".provision-history h2")
                .text())
        .isEqualTo("History of point (c)");
  }

  @Test
  void opensTheChangeOfAnActThatDoesNotCount() throws UnsupportedEncodingException {
    prepared(
        AVSEC,
        "02015R1998-20200702",
        "02015R1998-20210315",
        "02015R1998-20210701",
        "02015R1998-20211231",
        "02015R1998-20220301");
    var address = "/eli/reg_impl/2015/1998/eng/after/32021R0255";
    var route = address + "/changes/deleted/anx/level_ATTACHMENT-3-B/level_1/level_1";
    var html = page(address);
    var sign =
        html.select("a.act-sign.other").stream()
            .filter(each -> each.attr("hx-get").equals(route))
            .findFirst()
            .orElseThrow();
    assertThat(sign.text()).isEqualTo("2019/413");
    assertThat(fragment(route).select(".summary").text())
        .startsWith("2019/413 deleted")
        .contains("Applies from the day in Article 3 of 2019/413.");
  }

  @Test
  void opensHistoryInPublicationOrderAndShowsTheSelectedActsWording()
      throws UnsupportedEncodingException {
    var act = new ActIdentifier("32008R0767");
    prepared(
        act,
        "02008R0767-20260612",
        "02008R0767-20251012",
        "02008R0767-20231227",
        "02008R0767-20230803",
        "02008R0767-20220803",
        "02008R0767-20210803",
        "02008R0767-20190611",
        "02008R0767-20171229");
    var address = "/eli/reg/2008/767/eng/after/32024R1356";
    var route = address + "/history/art_6/par_2";
    var tag = page(address).select("[id='art_6/par_2'] > a.tag").first();
    assertThat(tag).isNotNull();
    assertThat(tag.attr("hx-get")).isEqualTo(route);
    var history = fragment(route);
    assertThat(history.select("h2").text()).isEqualTo("History of paragraph 2");
    assertThat(history.select("li a").eachText())
        .map(line -> line.split(" ", 2)[0])
        .containsExactly("2024/1356", "2021/1152", "2021/1134", "2019/817");
    var older = history.select("li a").get(1);
    assertThat(older.attr("hx-get")).isEqualTo("%s?amendment=32021R1152", route);
    var change = fragment(older.attr("hx-get"));
    assertThat(change.select(".summary").text()).startsWith("2021/1152 replaced paragraph 2.");
    assertThat(change.select(".wording > div").eachText())
        .hasSize(2)
        .allSatisfy(text -> assertThat(text).contains("duly authorised staff"));
    assertThat(change.select(".wording > div").get(0).text())
        .isNotEqualTo(change.select(".wording > div").get(1).text());
    var throughArticle = fragment(history.select("li a").get(2).attr("hx-get"));
    assertThat(throughArticle.select(".summary").text()).startsWith("2021/1134");
    assertThat(throughArticle.select(".wording > div").eachText())
        .hasSize(2)
        .allSatisfy(text -> assertThat(text).contains("duly authorised staff"));
    assertThat(page(older.attr("href")).select(tag.attr("hx-target") + " .open-change").text())
        .isEqualTo(change.select(".open-change").text());
  }

  @Test
  void answersNotFoundForMissingDetailAddresses() {
    prepared(AVSEC, "02015R1998-20260101", "02015R1998-20260322", "02015R1998-20261001");
    assertThat(get("/eli/reg_impl/2015/1998/xxx/changes/art_1")).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(get("/eli/reg/2099/1/eng/history/art_1")).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(get(AFTER_2026_449 + "/changes/art_999")).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(get(AFTER_2026_449 + "/history/art_999")).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(get(AFTER_2026_449 + "/history/anx/pnt_8.1.2.3/pnt_c?amendment=32099R0001"))
        .hasStatus(HttpStatus.NOT_FOUND);
    assertThat(get(AFTER_2026_449 + "?change=art_999")).hasStatus(HttpStatus.NOT_FOUND);
  }

  @Test
  void showsTheLastTextAtTheAddressOfTheAct() throws UnsupportedEncodingException {
    prepared(AVSEC, "02015R1998-20260101", "02015R1998-20260322", "02015R1998-20261001");

    var html = page("/eli/reg_impl/2015/1998/eng");

    assertThat(html.select(".which .selected").text())
        .isEqualTo("After 2026/449. Applies from 22 March 2026.");
    assertThat(html.select(".act-acts [aria-current=page]").attr("href")).isEqualTo(AFTER_2026_449);
  }

  @Test
  void showsTheActAsAdopted() throws UnsupportedEncodingException {
    prepared(AVSEC, "32015R1998");

    var html = page("/eli/reg_impl/2015/1998/eng/adopted");

    assertThat(html.select(".which .selected").text()).startsWith("2015/1998 as adopted.");
    assertThat(html.select(".which a.count")).isEmpty();
    assertThat(html.select(".act-text .change-sign")).isEmpty();
    assertThat(html.select(".act-text .legal-text")).isNotEmpty();
    assertThat(html.select(".act-acts [aria-current=page]").attr("href"))
        .isEqualTo("/eli/reg_impl/2015/1998/eng/adopted");
    assertNoIdentifierOfTheData(html);
  }

  @Test
  void showsAnActThatNoActChangedWithItsCorrigendum() throws UnsupportedEncodingException {
    prepared(GDPR, "32016R0679");
    var page = pages.open(GDPR, ENGLISH, new ActPages.Selection.Last(), null);

    var html = page("/eli/reg/2016/679/eng");

    assertThat(html.select(".which .selected").text())
        .isEqualTo("2016/679 as adopted. Applies from 25 May 2018.");
    assertThat(html.select(".act-acts .line")).isEmpty();
    assertThat(html.select(".act-acts .unamended").text()).isEqualTo("No act changed this act.");
    assertThat(html.select(".act-acts .corrigenda a").eachAttr("href"))
        .containsExactlyElementsOf(
            page.corrigenda().stream().map(each -> each.eurLex().toString()).toList());
    assertThat(html.select(".act-acts .corrigenda").text())
        .startsWith("Corrected by Corrigendum 2 to 2016/679");
    assertThat(page("/eli/reg/2016/679/eng/adopted").select(".which .selected").text())
        .isEqualTo("2016/679 as adopted. Applies from 25 May 2018.");
    assertNoIdentifierOfTheData(html);
  }

  @Test
  void comparesWithTheTextAfterADifferentAct() throws UnsupportedEncodingException {
    prepared(
        AVSEC,
        "02015R1998-20200702",
        "02015R1998-20210315",
        "02015R1998-20210701",
        "02015R1998-20211231",
        "02015R1998-20220301");
    var page = pages.open(AVSEC, ENGLISH, new ActPages.Selection.After(FEBRUARY_2021), EVENT);

    var html = page("/eli/reg_impl/2015/1998/eng/after/32021R0255?with=32019R0413");

    assertThat(html.select(".which .selected").text())
        .isEqualTo("After 2021/255. Applies from 11 March 2021.");
    assertThat(html.select(".which .compared").text())
        .isEqualTo("Compared with the text after 2019/413.");
    assertThat(html.select(".which a.count").text()).isEqualTo("%d changes", page.count());
    assertThat(html.select(".act-acts [aria-current=page]").attr("href"))
        .isEqualTo("/eli/reg_impl/2015/1998/eng/after/32021R0255");
    assertNoIdentifierOfTheData(html);
  }

  @Test
  void stepsThroughTheChangesThatCountInTheOrderOfTheText() throws UnsupportedEncodingException {
    prepared(AVSEC, "02015R1998-20260101", "02015R1998-20260322", "02015R1998-20261001");
    var page = pages.open(AVSEC, ENGLISH, new ActPages.Selection.After(FEBRUARY_2026), null);
    var counted =
        pages.text(page).orElseThrow().signs().stream().filter(ActText.Sign::counts).toList();

    var html = page(AFTER_2026_449);

    var steps = html.select(".which .steps");
    assertThat(steps.attr("data-count")).isEqualTo(String.valueOf(page.count()));
    assertThat(steps.select("a.count").attr("href"))
        .isEqualTo("#change-%d", counted.getFirst().number());
    assertThat(steps.select("button").eachText()).containsExactly("Previous", "Next");
    assertThat(steps.select("button").eachAttr("type")).containsOnly("button");
    assertThat(html.select("a.act-sign[data-step]").eachAttr("data-step"))
        .hasSize(page.count())
        .containsExactlyElementsOf(
            counted.stream().map(sign -> String.valueOf(sign.step())).toList());
    assertThat(html.select(".next-change").eachAttr("href"))
        .containsExactlyElementsOf(
            counted.stream().skip(1).map(sign -> "#change-" + sign.number()).toList());
    assertThat(html.select(".which a.switch").text()).isEqualTo("Hide the changes");
    assertThat(html.select(".which a.switch").attr("href"))
        .isEqualTo("%s?changes=hidden", AFTER_2026_449);
  }

  @Test
  void hidesTheChangesAndShowsThePlainLaterText() throws UnsupportedEncodingException {
    prepared(AVSEC, "02015R1998-20260101", "02015R1998-20260322", "02015R1998-20261001");
    var page = pages.open(AVSEC, ENGLISH, new ActPages.Selection.After(FEBRUARY_2026), null);
    var plain = pages.plainText(page).orElseThrow();

    var html = page(AFTER_2026_449 + "?changes=hidden");

    assertThat(html.select(".which .selected").text())
        .isEqualTo("After 2026/449. Applies from 22 March 2026.");
    assertThat(html.select(".which .count").text()).isEqualTo("%d changes", page.count());
    assertThat(html.select(".which .steps, .which a.count, .which button")).isEmpty();
    assertThat(html.select(".which a.switch").text()).isEqualTo("Show the changes");
    assertThat(html.select(".which a.switch").attr("href")).isEqualTo(AFTER_2026_449);
    var text = html.select(".act-text");
    assertThat(text.select(".legal-text")).isNotEmpty();
    // The legal text marks the words that an act put in (ins.changed), with no colour. The marks of
    // a comparison are ins.diff and del.
    assertThat(
            text.select(".change-sign, .act-sign, .next-change, del, ins.diff, .change, .removed"))
        .isEmpty();
    assertThat(text.select("[hx-get*=/changes/]")).isEmpty();
    assertThat(html.select(".act-outline .changed")).isEmpty();
    assertThat(html.select(".act-outline a.section")).isNotEmpty();
    assertThat(Objects.requireNonNull(html.getElementById("anx/pnt_8.1.2.3/pnt_c")).text())
        .isEqualTo(
            "(c) x-ray equipment applied in accordance with Attachment 6-J to the Annex to "
                + "Implementing Decision C(2015) 8005;");
    assertThat(text.select("[id]").eachAttr("id"))
        .containsAll(
            html.select(".act-outline a.section").eachAttr("href").stream()
                .map(href -> href.substring(1))
                .toList());
    assertThat(plain.text()).isEqualTo(((ActPage.Ready) page.texts()).later());
    assertThat(html.select(".act-acts .line[aria-current=page]").attr("href"))
        .isEqualTo("%s?changes=hidden", AFTER_2026_449);
    assertNoIdentifierOfTheData(html);
  }

  @Test
  void comparesWithEachActOfTheListAndEndsTheComparison() throws UnsupportedEncodingException {
    prepared(
        AVSEC,
        "02015R1998-20200702",
        "02015R1998-20210315",
        "02015R1998-20210701",
        "02015R1998-20211231",
        "02015R1998-20220301");
    var address = "/eli/reg_impl/2015/1998/eng/after/32021R0255";
    var page = pages.open(AVSEC, ENGLISH, new ActPages.Selection.After(FEBRUARY_2021), null);

    var html = page(address);

    var form = html.select(".act-acts form.compare");
    assertThat(form.attr("method")).isEqualToIgnoringCase("get");
    assertThat(form.attr("action")).isEqualTo(address);
    assertThat(form.select("label").text()).isEqualTo("Compare with a different amending act");
    var choices = form.select("select[name=with] option");
    assertThat(choices.eachAttr("value"))
        .containsExactlyElementsOf(
            page.amendingActs().stream()
                .filter(line -> !line.selected())
                .map(line -> line.reference().act().celex())
                .toList());
    assertThat(choices.first()).isNotNull();
    assertThat(Objects.requireNonNull(choices.first()).text()).isEqualTo("2015/1998 as adopted");
    assertThat(choices.eachAttr("value"))
        .allSatisfy(with -> assertThat(get(address + "?with=" + with)).hasStatusOk());

    var compared = page(address + "?with=32019R0413");
    assertThat(compared.select(".which .compared").text())
        .isEqualTo("Compared with the text after 2019/413.");
    assertThat(compared.select(".which a.end").text()).isEqualTo("End the comparison");
    assertThat(compared.select(".which a.end").attr("href")).isEqualTo(address);
    assertThat(compared.select(".act-acts option[selected]").attr("value")).isEqualTo("32019R0413");
    assertThat(compared.select(".act-sign")).isNotEmpty();
    assertThat(compared.select(".act-sign.other")).isEmpty();
    assertThat(compared.select(".act-sign .acts").eachText())
        .allSatisfy(acts -> assertThat(acts).isNotBlank());
    var hidden = page(address + "?with=32019R0413&changes=hidden");
    assertThat(hidden.select(".act-text .change-sign")).isEmpty();
    assertThat(hidden.select(".which a.switch").attr("href"))
        .isEqualTo("%s?with=32019R0413", address);
  }

  @Test
  void streamsTheProgressOfThePreparationAndItsEnd() throws Exception {
    var act = catalogued(AVSEC);
    var statuses = new LinkedHashMap<Version, Text>();
    act.versions(ENGLISH).forEach(version -> statuses.put(version, new Text.Waiting(0)));
    var waiting = new Preparation(AVSEC, ENGLISH, Instant.EPOCH, null, statuses, List.of(), 0);
    when(texts.prepare(act, ENGLISH)).thenReturn(waiting);

    var html = page(AFTER_2026_449);
    var progress = Objects.requireNonNull(html.selectFirst(".act-text [hx-sse:connect]"));
    assertThat(progress.attr("hx-sse:connect")).isEqualTo(AFTER_2026_449);
    assertThat(progress.attr("hx-sse:close")).isEqualTo("settled");
    assertThat(html.select(".act-text .preparing").attr("hx-trigger")).isEqualTo("settled");
    assertThat(html.select(".act-text .preparing").attr("hx-get")).isEqualTo(AFTER_2026_449);
    assertThat(html.select("head script[src*=hx-sse]")).hasSize(1);

    var stream =
        mvc.get()
            .uri(URI.create(progress.attr("hx-sse:connect")))
            .accept(MediaType.TEXT_EVENT_STREAM)
            .asyncExchange();
    assertThat(stream.getResponse().getContentType()).startsWith("text/event-stream");
    assertThat(stream.getResponse().getContentAsString())
        .isEqualTo(
            "data: The viewer is preparing the texts of this act. 0 of %d texts are ready.\n\n",
            statuses.size());

    prepared(AVSEC, "02015R1998-20260101", "02015R1998-20260322", "02015R1998-20261001");
    events.publishEvent(new Broadcast<>(new PreparationChanged(AVSEC, ENGLISH)));

    assertThat(stream.getResponse().getContentAsString())
        .matches("data: [^\\n]* texts are ready\\.\n\nevent:settled\ndata: ?\n\n");
    assertThat(page(AFTER_2026_449).select("[hx-sse:connect], head script[src*=hx-sse]")).isEmpty();
    // With the extension of htmx, each request of the page also accepts server-sent events.
    assertThat(
            mvc.get()
                .uri(URI.create(AFTER_2026_449))
                .header(HttpHeaders.ACCEPT, "text/html, text/event-stream")
                .exchange(WAIT))
        .hasStatusOk()
        .hasContentType("text/html;charset=UTF-8");
  }

  @Test
  void triesAgainTheTextsThatFailed() throws UnsupportedEncodingException {
    var act = catalogued(AVSEC);
    var statuses = new LinkedHashMap<Version, Text>();
    act.versions(ENGLISH)
        .forEach(version -> statuses.put(version, new Text.Failed(Failure.ERROR, null)));
    var failed =
        new Preparation(AVSEC, ENGLISH, Instant.EPOCH, Instant.EPOCH, statuses, List.of(), 0);
    when(texts.prepare(act, ENGLISH)).thenReturn(failed);
    when(texts.preparation(act, ENGLISH)).thenReturn(failed);

    var html = page(AFTER_2026_449);

    assertThat(html.select(".act-text .state").text())
        .isEqualTo("The preparation of this text failed.");
    var form = html.select(".act-text form.retry");
    assertThat(form.attr("method")).isEqualToIgnoringCase("post");
    assertThat(form.attr("action")).isEqualTo(AFTER_2026_449);
    assertThat(form.select("button").text()).isEqualTo("Try again");
    assertThat(mvc.post().uri(URI.create(form.attr("action"))).exchange(WAIT))
        .hasStatus(HttpStatus.SEE_OTHER)
        .hasHeader(HttpHeaders.LOCATION, AFTER_2026_449);
    verify(texts).retry(act, ENGLISH);
  }

  @Test
  void saysThatTheTextsArePrepared() throws UnsupportedEncodingException {
    var act = catalogued(AVSEC);
    var statuses = new LinkedHashMap<Version, Text>();
    act.versions(ENGLISH).forEach(version -> statuses.put(version, new Text.Waiting(0)));
    var waiting = new Preparation(AVSEC, ENGLISH, Instant.EPOCH, null, statuses, List.of(), 0);
    when(texts.prepare(act, ENGLISH)).thenReturn(waiting);

    var html = page(AFTER_2026_449);

    assertThat(html.select("h1.title").text()).isEqualTo(act.title(ENGLISH).orElseThrow());
    assertThat(Objects.requireNonNull(html.selectFirst(".act-text .state")).text())
        .isEqualTo(
            "The viewer is preparing the texts of this act. 0 of %d texts are ready.",
            statuses.size());
    assertThat(html.select(".act-text .state a").attr("href")).isEqualTo(AFTER_2026_449);
    assertThat(html.select(".act-text .legal-text")).isEmpty();
    assertThat(html.select(".act-acts .line")).isNotEmpty();
  }

  @Test
  void saysThatNoTextHasTheAct() throws UnsupportedEncodingException {
    var act = prepared(SIS);
    var eli = Objects.requireNonNull(act.eli()).path();

    var html = page("/eli/" + eli + "/eng/after/32021R1133");

    assertThat(html.select(".act-text .state").text())
        .isEqualTo("The Publications Office has no text after 2021/1133.");
    assertThat(html.select(".act-text .legal-text")).isEmpty();
  }

  @Test
  void answersNotFoundForAnAddressWithNoPage() {
    prepared(AVSEC, "02015R1998-20261001");
    var absent =
        Arrays.stream(Language.values())
            .filter(language -> catalogued(AVSEC).versions(language).isEmpty())
            .findFirst();

    assertThat(get("/eli/reg_impl")).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(get("/eli/reg_impl/2015/1998/xxx")).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(get("/eli/reg_impl/2015/1998/eng/after/32099R0001")).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(get(AFTER_2026_449 + "?with=32099R0001")).hasStatus(HttpStatus.NOT_FOUND);
    absent.ifPresent(language ->
        assertThat(
                get(
                    "/eli/reg_impl/2015/1998/"
                        + language.code().toLowerCase(java.util.Locale.ROOT)))
            .hasStatus(HttpStatus.NOT_FOUND));
  }

  @Test
  void answersNotFoundForAnActThatNoOneHas() throws UnsupportedEncodingException {
    var result = get("/eli/reg/2099/1/eng");

    assertThat(result).hasStatus(HttpStatus.NOT_FOUND).hasContentType("text/html;charset=UTF-8");
    var html = Jsoup.parse(result.getResponse().getContentAsString());
    assertThat(Objects.requireNonNull(html.selectFirst("main p")).text())
        .isEqualTo("The Publications Office has no act with this address.");
    assertThat(html.select("main a[href=/]").text()).isEqualTo("Find an act");
  }

  @Test
  void saysThatThePublicationsOfficeDidNotAnswerInTime() throws UnsupportedEncodingException {
    var eli = new Eli("reg/2099/2");
    when(acts.find(eli))
        .thenAnswer(asked -> {
          Thread.sleep(ActController.WAIT.plusSeconds(5));
          return Optional.empty();
        });
    var failing = new Eli("reg/2099/3");
    when(acts.find(failing)).thenThrow(new IllegalStateException("Cellar is down"));

    var late = get("/eli/reg/2099/2/eng");
    var failed = get("/eli/reg/2099/3/eng/adopted");

    assertThat(late).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
    var html = Jsoup.parse(late.getResponse().getContentAsString());
    assertThat(Objects.requireNonNull(html.selectFirst("main p")).text())
        .isEqualTo("The Publications Office did not answer in time. Try again after some seconds.");
    assertThat(html.select("main a").attr("href")).isEqualTo("/eli/reg/2099/2/eng");
    assertThat(failed).hasStatus(HttpStatus.SERVICE_UNAVAILABLE);
    assertThat(Jsoup.parse(failed.getResponse().getContentAsString()).select("main a").attr("href"))
        .isEqualTo("/eli/reg/2099/3/eng/adopted");
  }

  /**
   * The words of the page have no CELEX number, no ELI and no name of a stored text. The legal text
   * is not words of the viewer: the Official Journal prints the ELI of an act in it.
   */
  private static void assertNoIdentifierOfTheData(Document html) {
    var words = html.body().clone();
    words.select(".legal-text").remove();
    assertThat(IDENTIFIER.matcher(words.text()).results().map(found -> found.group()).toList())
        .isEmpty();
  }

  private Document page(String uri) throws UnsupportedEncodingException {
    var result = get(uri);
    assertThat(result).hasStatusOk().hasContentType("text/html;charset=UTF-8");
    var html = result.getResponse().getContentAsString();
    assertThat(html).startsWith("<!doctype html><html").doesNotContain("<!--");
    return Jsoup.parse(html);
  }

  private Document fragment(String uri) throws UnsupportedEncodingException {
    var result = get(uri);
    assertThat(result).hasStatusOk().hasContentType("text/html;charset=UTF-8");
    var html = result.getResponse().getContentAsString();
    assertThat(html).startsWith("<section").doesNotContain("<!doctype");
    return Jsoup.parse(html);
  }

  private MvcTestResult get(String uri) {
    return mvc.get().uri(URI.create(uri)).exchange(WAIT);
  }

  private Act catalogued(ActIdentifier id) {
    var act = RecordedActs.act(id);
    when(acts.catalogued(id)).thenReturn(Optional.of(act));
    when(acts.catalogued(any(Eli.class)))
        .thenAnswer(
            asked -> asked.getArgument(0).equals(act.eli()) ? Optional.of(act) : Optional.empty());
    return act;
  }

  /** Stores the sample texts {@code names} of the act, and gives them as its ready texts. */
  private Act prepared(ActIdentifier id, String... names) {
    var act = catalogued(id);
    var byVersion = new LinkedHashMap<Version, Text>();
    var tags = new LinkedHashMap<Version, TextTags>();
    for (var name : names) {
      var version =
          act.versions(ENGLISH).stream()
              .filter(each -> each.celex().equals(name))
              .findFirst()
              .orElseThrow();
      var path =
          LegalTexts.samples()
              .filter(sample -> sample.endsWith("/" + name + ".xml"))
              .findFirst()
              .orElseThrow();
      var text = content.store(name, ENGLISH, "the-act-page-test", LegalTexts.sample(path));
      byVersion.put(version, new Text.Ready(text));
      var outlined = content.outlined(text).orElseThrow();
      tags.put(version, TextTags.of(outlined.outline(), outlined.tags()));
    }
    var preparation =
        new Preparation(id, ENGLISH, Instant.EPOCH, Instant.EPOCH, byVersion, List.of(), 0);
    when(texts.prepare(act, ENGLISH)).thenReturn(preparation);
    when(texts.preparation(act, ENGLISH)).thenReturn(preparation);
    when(texts.tags(preparation)).thenReturn(tags);
    return act;
  }
}
