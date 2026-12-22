// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view;

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ComparedLaw;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Eli;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ShortDay;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * The Compare page of an act: the law on two days. The composables are in {@code
 * catalogue/web/Preparing.kt} and {@code catalogue/web/Compare.kt}. The rules decide which state it
 * is ({@link ComparedLaw}): this type only puts that answer into the parts of the page.
 *
 * <p>The page is the catalogue's: the head of the act, the two days, the amending acts between
 * them, and the states of its preparation. What the comparison found is the comparison module's.
 * The page has a slot for it, which htmx fills from an address of that module.
 */
public sealed interface ComparePage {

  /** Returns the title of the page. */
  Message title();

  private static Message title(String cited, LocalDate from, LocalDate to) {
    return Message.of("compare.title")
        .with("cited", cited)
        .with("from", new ShortDay(from))
        .with("to", new ShortDay(to));
  }

  /** Returns the head of the act. */
  MastheadView masthead();

  /**
   * The page while the viewer prepares the act.
   *
   * @param preparing the progress, and what the catalogue knows about the act
   */
  record Preparing(Message title, MastheadView masthead, PreparingView preparing)
      implements ComparePage {}

  /**
   * The page of an act that is prepared, or of a day that has no text.
   *
   * @param compare the two days, and the amending acts between them
   * @param changes the changes, or what stands in their place
   * @param arriving the notice of new texts that the viewer prepares now, or null
   * @param arrived whether the reader comes from the preparing page. The content then fades in.
   * @param view the code of the view of the comparison module, as the reader gave it, or null
   */
  record Prepared(
      Message title,
      MastheadView masthead,
      CompareView compare,
      Changes changes,
      @Nullable ArrivingView arriving,
      boolean arrived,
      @Nullable String view)
      implements ComparePage {}

  /** The region of the changes: the slot that loads them, or what stands in their place. */
  sealed interface Changes {

    /**
     * Both texts are built: the slot loads the changes from the comparison module.
     *
     * @param differences the address of the changes in the comparison module. For one provision,
     *     the address of its wording on the two days.
     * @param said what the page compares, for the status line while the changes load
     */
    record Loading(String differences, Message said) implements Changes {}

    /**
     * One text shows the law on the two days: the wording is the same.
     *
     * @param read the address of Read for the later day
     * @param reading the words of the link to Read
     */
    record Same(String read, Message reading) implements Changes {}

    /** A text of a version that appeared after the act was prepared: the viewer prepares it now. */
    record Arriving() implements Changes {}

    /** No changes: the panel says why. */
    record Failed(FailureView failure) implements Changes {}
  }

  /**
   * Returns the page of {@code compared}.
   *
   * @param eli the ELI of the act, from the address of the page
   * @param language the language of the address
   * @param occurrence the eId of the provision that the page is limited to, or null
   * @param view the code of the view of the comparison module, as the reader gave it, or null
   * @param arrived whether the reader comes from the preparing page
   * @param frame the frame of the page: its address, and the last search of the reader
   * @param versions the versions of the act in the language
   * @param textFrom the languages that the versions of the earlier day have
   * @param textTo the languages that the versions of the later day have
   * @param dates what the dates of the act tell the page, for the earlier day
   * @param cite how the page cites an act that the act names
   * @param plain how the page cites an act by its number alone
   */
  static ComparePage of(
      ComparedLaw compared,
      Eli eli,
      Language language,
      @Nullable String occurrence,
      @Nullable String view,
      boolean arrived,
      Frame frame,
      InTheLanguage versions,
      Set<Language> textFrom,
      Set<Language> textTo,
      WhatTheDatesTell dates,
      Function<ActIdentifier, String> cite,
      Function<ActIdentifier, String> plain) {
    var days = compared.days();
    return switch (compared) {
      case ComparedLaw.BeforeTheAct before ->
          new Prepared(
              title(plain.apply(before.overTime().act().id()), days.from(), days.to()),
              MastheadView.comparing(
                  before.overTime(), days.from(), days.to(), occurrence, textFrom, textTo),
              CompareView.before(before.overTime(), days.from(), days.to(), cite, plain),
              new Changes.Failed(
                  FailureView.comparingBefore(
                      before.overTime().act(),
                      days.from(),
                      before.afterFirst(),
                      before.today(),
                      language,
                      dates,
                      plain.apply(before.overTime().act().id()))),
              null,
              false,
              view);
      case ComparedLaw.Preparing preparing ->
          new Preparing(
              title(plain.apply(preparing.overTime().act().id()), days.from(), days.to()),
              MastheadView.comparing(
                      preparing.overTime(), days.from(), days.to(), occurrence, textFrom, textTo)
                  .whilePreparing(),
              PreparingView.comparing(
                  preparing.overTime().act(),
                  preparing.preparation(),
                  days.from(),
                  days.to(),
                  frame.here(),
                  preparing.now(),
                  plain));
      case ComparedLaw.Prepared ready ->
          new Prepared(
              title(plain.apply(ready.overTime().act().id()), days.from(), days.to()),
              MastheadView.comparing(
                  ready.overTime(), days.from(), days.to(), occurrence, textFrom, textTo),
              CompareView.of(
                  ready.compared(), days.from(), days.to(), occurrence, ready.today(), cite, plain),
              changes(ready, eli, language, occurrence, view, frame, versions, plain),
              ArrivingView.of(ready.preparation()).orElse(null),
              arrived,
              view);
    };
  }

  /**
   * Returns the region of the changes of an act that is prepared in the language.
   *
   * <ul>
   *   <li>If one text shows the law on the two days, it says that the wording is the same.
   *   <li>If no text of the act could be built, it is the failure panel of the act. The panel links
   *       back to the last search of the reader, if there is one.
   *   <li>If a text could not be built, it is the failure panel of that text. Try again posts to
   *       the page.
   *   <li>If both texts are built, it is the slot that loads the changes from the comparison
   *       module. For one provision, the slot loads the wording of the provision on the two days.
   *   <li>Otherwise, a version appeared after the act was prepared: the viewer prepares its text.
   * </ul>
   */
  private static Changes changes(
      ComparedLaw.Prepared ready,
      Eli eli,
      Language language,
      @Nullable String occurrence,
      @Nullable String view,
      Frame frame,
      InTheLanguage versions,
      Function<ActIdentifier, String> plain) {
    var act = ready.overTime().act();
    var preparation = ready.preparation();
    var from = ready.earlier();
    var to = ready.later();
    var days = ready.days();
    if (from.equals(to)) {
      return new Changes.Same(
          Links.read(eli, days.to(), language),
          Message.of("compare.same.read").with("day", days.to()));
    }
    if (preparation.ready() == 0) {
      return new Changes.Failed(FailureView.act(act, preparation, frame.here(), frame.results()));
    }
    // Both texts are in the language, because the versions come from the timeline in it.
    var earlier = Objects.requireNonNull(preparation.texts().get(from));
    var later = Objects.requireNonNull(preparation.texts().get(to));
    if (earlier instanceof Text.Failed failed) {
      return new Changes.Failed(
          FailureView.comparing(
              act, from, to, from, failed, language, frame.here(), versions, plain));
    }
    if (later instanceof Text.Failed failed && earlier instanceof Text.Ready) {
      return new Changes.Failed(
          FailureView.comparing(
              act, from, to, to, failed, language, frame.here(), versions, plain));
    }
    if (!(earlier instanceof Text.Ready) || !(later instanceof Text.Ready)) {
      return new Changes.Arriving();
    }
    var fragments = Links.page(eli, from, to, language, null, view).on(days.from(), days.to());
    return new Changes.Loading(
        occurrence == null ? fragments.differences() : fragments.sides(List.of(occurrence)),
        Message.of("compare.comparing").with("from", days.from()).with("to", days.to()));
  }
}
