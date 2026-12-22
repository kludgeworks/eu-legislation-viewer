// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Reading;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * The Read page of an act: the law on one day. The page is one of two kinds. While the viewer
 * prepares the act, it shows the progress. After that, it shows the Reading card and the text, or
 * what stands in the place of the text. The composables are in {@code catalogue/web/Preparing.kt}
 * and {@code catalogue/web/Read.kt}.
 *
 * <p>The page has no words: it has facts, addresses and messages. The rules are of the domain
 * ({@link Reading}): this type only puts a reading into the parts of the page.
 */
public sealed interface ReadPage {

  /** Returns the title of the page. */
  Message title();

  /** Returns the head of the act. */
  MastheadView masthead();

  /**
   * The page while the viewer prepares the act.
   *
   * @param preparing the progress, and what the catalogue knows about the act
   */
  record Preparing(Message title, MastheadView masthead, PreparingView preparing)
      implements ReadPage {}

  /**
   * The page of an act that is prepared, or of a day that has no text.
   *
   * @param card the Reading card
   * @param text the text, or what stands in its place
   * @param arriving the notice of new texts that the viewer prepares now, or null
   * @param stream the address of the stream that tells when the preparation changes. Null if the
   *     viewer prepares no text of the act.
   * @param self the address of the page, which the page asks for again when the stream tells
   * @param arrived whether the reader comes from the preparing page. The content then fades in.
   */
  record Prepared(
      Message title,
      MastheadView masthead,
      ReadingCard card,
      TextRegion text,
      @Nullable ArrivingView arriving,
      @Nullable String stream,
      String self,
      boolean arrived)
      implements ReadPage {}

  /** The region of the text: the text, or what stands in its place. */
  sealed interface TextRegion {

    /**
     * A text that the viewer built.
     *
     * @param content the address of the text in the content module
     * @param key the identity of the text, which is the id of its element. The page keeps an
     *     element with the same id when the day changes.
     * @param outline the outline of the text
     * @param tags when each act of a tag applies
     * @param divergenceNotes the divergence notes, where the text is not the law on the day
     * @param provision the address of the history of a provision
     * @param provisions the paths of the provisions that have a history and can have no tag
     * @param self the address of the page, for Try again
     * @param eurLex the address of the version on EUR-Lex
     */
    record Ready(
        String content,
        String key,
        Outline outline,
        TagsView tags,
        DivergenceNotesView divergenceNotes,
        String provision,
        List<String> provisions,
        String self,
        String eurLex)
        implements TextRegion {
      public Ready {
        provisions = List.copyOf(provisions);
      }
    }

    /** A text of a version that appeared after the act was prepared: the viewer prepares it now. */
    record Arriving() implements TextRegion {}

    /** No text: the panel says why. */
    record Failed(FailureView failure) implements TextRegion {}
  }

  /**
   * Returns the page of {@code reading} for the day {@code day}.
   *
   * @param arrived whether the reader comes from the preparing page
   * @param results the last search of the reader, for a link back to it, or null
   * @param versions the versions of the act in the language
   * @param dates what the dates of the act tell the page
   * @param cite how the page cites an act that the act names
   * @param plain how the page cites an act by its number alone
   */
  static ReadPage of(
      Reading reading,
      LocalDate day,
      boolean arrived,
      Frame.@Nullable Results results,
      InTheLanguage versions,
      WhatTheDatesTell dates,
      Function<ActIdentifier, String> cite,
      Function<ActIdentifier, String> plain) {
    var overTime = reading.overTime();
    var act = overTime.act();
    var language = overTime.language();
    var eli = Objects.requireNonNull(act.eli(), () -> act.id() + " has no ELI to link by");
    var self = Links.read(eli, day, language);
    var cited = plain.apply(act.id());
    var title = ReadingCard.title(cited, day);
    var masthead = MastheadView.reading(overTime, reading.version(), day);
    return switch (reading) {
      case Reading.BeforeTheAct before ->
          new Prepared(
              title,
              masthead,
              ReadingCard.before(overTime, day, cite, plain),
              new TextRegion.Failed(
                  FailureView.before(act, day, before.today(), language, dates, cited)),
              null,
              null,
              self,
              false);
      case Reading.NotInTheLanguage missing ->
          new Prepared(
              title,
              masthead,
              ReadingCard.of(
                  overTime,
                  missing.version(),
                  day,
                  missing.today(),
                  List.of(),
                  missing.law(),
                  versions,
                  dates,
                  cite,
                  plain),
              new TextRegion.Failed(
                  FailureView.missing(act, missing.version(), language, self, versions, plain)),
              null,
              null,
              self,
              false);
      case Reading.Preparing preparing ->
          new Preparing(
              title,
              masthead.whilePreparing(),
              PreparingView.reading(
                  act, preparing.preparation(), day, self, preparing.now(), plain));
      case Reading.Prepared ready -> {
        var arriving = ArrivingView.of(ready.preparation());
        yield new Prepared(
            title,
            masthead,
            ReadingCard.of(
                overTime,
                ready.version(),
                day,
                ready.today(),
                ready.named(),
                ready.law(),
                versions,
                dates,
                cite,
                plain),
            text(ready, self, results, versions, cite, plain),
            arriving.orElse(null),
            arriving.map(_ -> Links.prepare(eli, language)).orElse(null),
            self,
            arrived);
      }
    };
  }

  /**
   * Returns the region of the text of a version, after the act is prepared.
   *
   * <ul>
   *   <li>If the version is not in the language, it is the failure panel for a missing version.
   *   <li>If the viewer built no text of the act, it is the failure panel of the act. The panel
   *       links back to the last search of the reader, if there is one.
   *   <li>If the text is built, it is the text, with the divergence notes where it is not the law
   *       on the day.
   *   <li>If only this text failed, it is the failure panel of the version.
   *   <li>If the version appeared after the act was prepared, the viewer prepares the text now.
   * </ul>
   */
  private static TextRegion text(
      Reading.Prepared ready,
      String self,
      Frame.@Nullable Results results,
      InTheLanguage versions,
      Function<ActIdentifier, String> cite,
      Function<ActIdentifier, String> plain) {
    var overTime = ready.overTime();
    var act = overTime.act();
    var language = overTime.language();
    var version = ready.version();
    var preparation = ready.preparation();
    var text = preparation.texts().get(version);
    if (text == null) {
      return new TextRegion.Failed(
          FailureView.missing(act, version, language, self, versions, plain));
    }
    if (preparation.ready() == 0) {
      return new TextRegion.Failed(FailureView.act(act, preparation, self, results));
    }
    return switch (text) {
      case Text.Ready built ->
          new TextRegion.Ready(
              "/content/" + built.text(),
              "text-" + built.text(),
              Objects.requireNonNull(ready.outline()),
              TagsView.of(overTime, version, versions, plain),
              DivergenceNotesView.of(
                  act, ready.law(), ready.text(), ready.touched(), language, ready.today(), cite),
              self + "/provision",
              ready.provisions().stream().map(ProvisionId::path).toList(),
              self,
              version.eurLex(language).toString());
      case Text.Waiting _, Text.Converting _ -> new TextRegion.Arriving();
      case Text.Failed failed ->
          new TextRegion.Failed(
              FailureView.reading(act, version, failed, language, self, versions, plain));
    };
  }
}
