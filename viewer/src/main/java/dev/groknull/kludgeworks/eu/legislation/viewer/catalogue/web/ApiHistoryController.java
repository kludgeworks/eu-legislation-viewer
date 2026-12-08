// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import static dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiActResources.ACT;
import static dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiActResources.code;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.AmendingHistory;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Histories;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.History;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionOnADay;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.TheStateOnADay.LegalState;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiActResources.DateModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.ApiActResources.ProvisionModel;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The history of an act on a day, in the API. It shows the same {@link History} as the history
 * page: the state of the act with the facts that give it, and how each amending act stands.
 */
/*
 * A handler takes the act and the language of its address as an ApiActAddress, which
 * ApiActAddressResolver gives. The check knows only the arguments that Spring gives.
 */
@SuppressWarnings("RequestMappingAnnotation")
@RestController
@RequestMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
class ApiHistoryController {
  /** The history of an act, by its changes to the text in a language. */
  private static final String HISTORY = ACT + "/history/texts/{language}";

  private final Histories histories;
  private final HistoryModelAssembler assembler;
  private final OverTimeModelAssembler overTimeAssembler;
  private final AmendingHistoryModelAssembler amendingAssembler;
  private final ProvisionHistoryModelAssembler provisionAssembler;

  ApiHistoryController(
      Histories histories,
      HistoryModelAssembler assembler,
      OverTimeModelAssembler overTimeAssembler,
      AmendingHistoryModelAssembler amendingAssembler,
      ProvisionHistoryModelAssembler provisionAssembler) {
    this.histories = histories;
    this.assembler = assembler;
    this.overTimeAssembler = overTimeAssembler;
    this.amendingAssembler = amendingAssembler;
    this.provisionAssembler = provisionAssembler;
  }

  /** Returns the history of the act on {@code day}, by its changes to the text in a language. */
  @GetMapping(HISTORY + "/on/{day}")
  EntityModel<HistoryModel> history(
      ApiActAddress address,
      @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day) {
    return assembler.toModel(histories.of(address.act(), address.language(), day));
  }

  /**
   * Returns the amending act {@code amending} in the history of the act on {@code day}: how it
   * stands, when it applies, and each of its changes with its state. It is what the page of the
   * amending act shows.
   */
  @GetMapping(HISTORY + "/on/{day}/amending/{amending}")
  EntityModel<AmendingHistoryModel> amending(
      ApiActAddress address,
      @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
      @PathVariable ActIdentifier amending) {
    return histories
        .amending(address.act(), amending, address.language(), day)
        .map(amendingAssembler::toModel)
        .orElseThrow(Requests::notFound);
  }

  /**
   * Returns the history of one provision of the text of the act on {@code day}: the acts that
   * changed it, each with the state of its change on the day. It is what the history of the
   * provision on the Read page shows. The rest of the path names the provision: its eId, {@code
   * deleted/} and the eId of a deleted provision that the text keeps, or {@code title}. For
   * example, {@code /api/acts/32018R2019/history/texts/eng/on/2025-06-23/provisions/deleted/art_2}.
   * It answers 404 if the text of the day is not built, or does not have the provision.
   */
  @GetMapping(HISTORY + "/on/{day}/provisions/{*provision}")
  EntityModel<ProvisionHistoryModel> provision(
      ApiActAddress address,
      @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
      @PathVariable("provision") String path) {
    return histories
        .provision(address.act(), address.language(), day, ProvisionId.ofPath(path.substring(1)))
        .map(provisionAssembler::toModel)
        .orElseThrow(Requests::notFound);
  }

  /**
   * Returns the history of the act of the two days {@code from} and {@code to}, in their order: the
   * amending acts between them, and how each amending act stands on the later day.
   */
  @GetMapping(HISTORY + "/from/{from}/to/{to}")
  EntityModel<HistoryModel> between(
      ApiActAddress address,
      @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
      @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
    return assembler.toModel(histories.between(address.act(), address.language(), from, to));
  }

  /**
   * Returns the states of the act itself for each day, and how each amending act stands for each
   * day. The history of a day is read from the same answer: {@code av:on}.
   */
  @GetMapping(HISTORY)
  EntityModel<OverTimeModel> overTime(ApiActAddress address) {
    return overTimeAssembler.toModel(histories.overTime(address.act(), address.language()));
  }

  /**
   * An act for each day, as the API shows it.
   *
   * @param state the states of the act itself, in order
   * @param amendingActs each amending act, oldest first, with its states in order
   */
  record OverTimeModel(
      List<PeriodModel<StateModel>> state, List<AmendingOverTimeModel> amendingActs) {}

  /**
   * A period.
   *
   * @param from its first day, or null if it has no start
   * @param until the first day of the next period, or null if it has no end
   * @param value what is true in it
   */
  record PeriodModel<T>(@Nullable LocalDate from, @Nullable LocalDate until, T value) {}

  /**
   * An amending act for each day.
   *
   * @param celex its CELEX number
   * @param state its state as a whole, in periods
   */
  record AmendingOverTimeModel(String celex, List<PeriodModel<String>> state) {}

  /**
   * The history of an act on a day, or of two days, as the API shows it. It gives each fact that
   * the history page shows.
   *
   * @param day the day. With two days, it is the second day.
   * @param first the first of two days. Null for one day.
   * @param act how the act is cited and where it was published
   * @param state the state of the act itself, with the facts that give it. Null with two days.
   * @param repealedBy the acts that repealed the act, if it is no longer in force
   * @param dates the dates of the act itself, each with the provisions that set it
   * @param unknownDays the provisions that set a day from which the act applies, where the data
   *     does not give the day
   * @param amendingActs each amending act, oldest first, as it stands on the day
   * @param between the amending acts between the two days. Null for one day.
   * @param corrigenda the corrigenda of the act
   */
  record HistoryModel(
      LocalDate day,
      @Nullable LocalDate first,
      ReferenceModel act,
      @Nullable StateModel state,
      List<ReferenceModel> repealedBy,
      List<DateModel> dates,
      List<ProvisionModel> unknownDays,
      List<AmendingModel> amendingActs,
      @Nullable BetweenModel between,
      List<CorrigendumModel> corrigenda) {

    static HistoryModel of(History history) {
      var state = history.state();
      var between = history.between();
      return new HistoryModel(
          history.day(),
          history.first(),
          ReferenceModel.of(history.reference()),
          state == null ? null : StateModel.of(state),
          history.repealedBy().stream().map(ReferenceModel::of).toList(),
          history.dates().stream().map(DateModel::of).toList(),
          history.unknownDays().stream().map(ProvisionModel::of).toList(),
          history.amendingActs().stream().map(AmendingModel::of).toList(),
          between == null ? null : BetweenModel.of(between),
          history.corrigenda().stream().map(CorrigendumModel::of).toList());
    }
  }

  /**
   * One amending act in the history of an act on a day, as the API shows it. It gives each fact
   * that the page of the amending act shows.
   *
   * @param day the day
   * @param act how the amending act is cited and where it was published
   * @param amends how the act that it amends is cited and where it was published
   * @param state its state as a whole on the day
   * @param applies how many of its changes apply
   * @param notApplying how many of its changes do not apply yet
   * @param notKnown how many of its changes have a state that the data does not tell
   * @param applying when it applies, as its dates tell. Null if the data has no dates of it.
   * @param inTheOrderOfTheText whether the changes are in the order of the text. They are in the
   *     order of the data while no text of the act is built.
   * @param wording the two texts that show the wording of the changes. Null if no version
   *     integrates the amending act, or if one of the two texts is not built.
   * @param changes each of its changes to the text in the language
   * @param parts the changes by the day from which they apply, in the order of the days
   * @param otherActs the CELEX numbers of the other acts that the first version with the amending
   *     act integrates
   * @param corrigenda the corrigenda of the amending act
   */
  record AmendingHistoryModel(
      LocalDate day,
      ReferenceModel act,
      ReferenceModel amends,
      String state,
      int applies,
      int notApplying,
      int notKnown,
      @Nullable ApplyingModel applying,
      boolean inTheOrderOfTheText,
      @Nullable WordingModel wording,
      List<ChangeModel> changes,
      List<PartModel> parts,
      List<String> otherActs,
      List<CorrigendumModel> corrigenda) {

    static AmendingHistoryModel of(AmendingHistory history) {
      var act = history.act();
      var language = history.language();
      var stands = history.stands();
      var applying = history.applying();
      var texts = history.texts();
      return new AmendingHistoryModel(
          history.day(),
          ReferenceModel.of(History.Reference.of(act, history.amending(), language)),
          ReferenceModel.of(History.Reference.of(act, act.id(), language)),
          code(stands.state().name()),
          stands.applies(),
          stands.notApplying(),
          stands.notKnown(),
          applying == null ? null : ApplyingModel.of(applying),
          history.latest() != null,
          texts == null ? null : new WordingModel(texts.earlier().date(), texts.later().date()),
          history.changes().stream().map(ChangeModel::of).toList(),
          history.parts().stream().map(PartModel::of).toList(),
          history.otherActs().stream().map(ActIdentifier::celex).toList(),
          history.corrigenda().stream().map(CorrigendumModel::of).toList());
    }
  }

  /**
   * The history of one provision of a text on a day, as the API shows it. It gives each fact that
   * the history of the provision on the Read page shows.
   *
   * @param day the day
   * @param provision the path of the provision: its eId, {@code deleted/} and the eId of a deleted
   *     provision that the text keeps, or {@code title}
   * @param text the date of the version whose text has the provision
   * @param name the provision, as a change of it names it. Null if no change names it.
   * @param changes each change that Cellar annotates at the provision, newest act first
   * @param deletedBy each act that deleted a deleted provision that the text keeps, where Cellar
   *     has no change of the act at it, newest first. The tag of the kept deletion names the act.
   * @param tagged each act that the text tags the provision with and that has no change, newest
   *     first. The data does not say what it did.
   * @param firstText the date of the first built text that has the provision, where the data names
   *     no act. Null if no built text has it, or if the data names an act.
   * @param integrating the dates of the first version that integrates each amending act of the
   *     history, in their order
   */
  record ProvisionHistoryModel(
      LocalDate day,
      String provision,
      LocalDate text,
      @Nullable String name,
      List<ProvisionChangeModel> changes,
      List<DeletionModel> deletedBy,
      List<TaggedModel> tagged,
      @Nullable LocalDate firstText,
      List<LocalDate> integrating) {

    static ProvisionHistoryModel of(ProvisionOnADay history) {
      var act = history.overTime().act();
      var language = history.overTime().language();
      var first = history.firstText();
      return new ProvisionHistoryModel(
          history.day(),
          history.provision().path(),
          history.reading().date(),
          history.name(),
          history.changes().stream()
              .map(change -> ProvisionChangeModel.of(act, language, change))
              .toList(),
          history.deletions().stream()
              .map(deletion -> DeletionModel.of(act, language, deletion))
              .toList(),
          history.tagging().stream().map(tagged -> TaggedModel.of(act, language, tagged)).toList(),
          history.history().acts().isEmpty() && first != null ? first.date() : null,
          history.integrating().stream().map(Version::date).toList());
    }
  }

  /**
   * One change of a provision, on a day.
   *
   * @param act how the act that made it is cited and where it was published
   * @param place where, in words, as EUR-Lex names it. Empty where the data has no name.
   * @param location where, as Cellar codes it
   * @param role what the act did, as for a change of an amending act
   * @param from the day it applies from, as Cellar has it, or null where Cellar has none
   * @param until the day it ends, for a change that lapses, or null for the others
   * @param appliesFrom the day from which it applies, as the dates of the act tell. Null if the
   *     data does not give one day.
   * @param state its state on the day
   * @param applying when the act applies as a whole. Null if Cellar has no dates of it.
   */
  record ProvisionChangeModel(
      ReferenceModel act,
      String place,
      String location,
      String role,
      @Nullable LocalDate from,
      @Nullable LocalDate until,
      @Nullable LocalDate appliesFrom,
      StateModel state,
      @Nullable ApplyingModel applying) {

    static ProvisionChangeModel of(Act act, Language language, ProvisionOnADay.Change change) {
      var amendment = change.change();
      var applying = change.onTheDay().whole();
      return new ProvisionChangeModel(
          ReferenceModel.of(History.Reference.of(act, amendment.act(), language)),
          amendment.place().words(),
          amendment.location().code(),
          code(amendment.role().name()),
          amendment.from(),
          amendment.until(),
          change.onTheDay().appliesFrom(),
          StateModel.of(change.onTheDay().state()),
          applying == null ? null : ApplyingModel.of(applying));
    }
  }

  /**
   * An act that deleted a deleted provision that the text keeps, where Cellar has no change of the
   * act at the provision, on a day.
   *
   * @param act how the act is cited and where it was published
   * @param appliesFrom the day from which the deletion applies: the day of the changes of the act
   *     at the provisions that hold the deleted provision. Null if the data does not give one day.
   * @param state the state of the deletion on the day
   * @param applying when the act applies as a whole. Null if Cellar has no dates of it.
   */
  record DeletionModel(
      ReferenceModel act,
      @Nullable LocalDate appliesFrom,
      StateModel state,
      @Nullable ApplyingModel applying) {

    static DeletionModel of(Act act, Language language, ProvisionOnADay.Deletion deletion) {
      var applying = deletion.onTheDay().whole();
      return new DeletionModel(
          ReferenceModel.of(History.Reference.of(act, deletion.act(), language)),
          deletion.onTheDay().appliesFrom(),
          StateModel.of(deletion.onTheDay().state()),
          applying == null ? null : ApplyingModel.of(applying));
    }
  }

  /**
   * An act that the text tags a provision with, and that has no change at it, on a day.
   *
   * @param act how the act is cited and where it was published
   * @param appliesFrom the day from which the act applies. Null if the data does not give one day.
   * @param state the state of the act on the day
   * @param applying when the act applies as a whole. Null if Cellar has no dates of it.
   */
  record TaggedModel(
      ReferenceModel act,
      @Nullable LocalDate appliesFrom,
      StateModel state,
      @Nullable ApplyingModel applying) {

    static TaggedModel of(Act act, Language language, ProvisionOnADay.Tagging tagged) {
      var applying = tagged.onTheDay().whole();
      return new TaggedModel(
          ReferenceModel.of(History.Reference.of(act, tagged.act(), language)),
          tagged.onTheDay().appliesFrom(),
          StateModel.of(tagged.onTheDay().state()),
          applying == null ? null : ApplyingModel.of(applying));
    }
  }

  /**
   * The two texts that show the wording of the changes of an amending act. The comparison of the
   * two days shows each change.
   *
   * @param from the date of the version before the first version that integrates the act
   * @param to the date of the first version that integrates the act
   */
  record WordingModel(LocalDate from, LocalDate to) {}

  /**
   * One change of an amending act, on a day.
   *
   * @param place where, in words, as EUR-Lex names it. Empty where the data has no name.
   * @param location where, as Cellar codes it. For example, {@code AN PO 8.1.2.3 PTA (c)}.
   * @param role what the act did: replacement, addition, deletion, repeal, amendment, extension,
   *     suspension, deferral or other
   * @param from the day it applies from, as Cellar has it, or null where Cellar has none
   * @param until the day it ends, for a change that lapses, or null for the others
   * @param languages the only languages it changes, by the EU's codes. Empty if it changes all of
   *     them.
   * @param appliesFrom the day from which it applies, as the dates of the amending act tell. Null
   *     if the data does not give one day.
   * @param state its state on the day
   * @param occurrences the eIds of the occurrences of the two texts that are the change. Empty if
   *     the two texts are not built.
   */
  record ChangeModel(
      String place,
      String location,
      String role,
      @Nullable LocalDate from,
      @Nullable LocalDate until,
      List<String> languages,
      @Nullable LocalDate appliesFrom,
      StateModel state,
      List<String> occurrences) {

    static ChangeModel of(AmendingHistory.Change change) {
      var amendment = change.change();
      return new ChangeModel(
          amendment.place().words(),
          amendment.location().code(),
          code(amendment.role().name()),
          amendment.from(),
          amendment.until(),
          amendment.languages().stream().map(language -> code(language.code())).sorted().toList(),
          change.appliesFrom(),
          StateModel.of(change.state()),
          change.occurrences());
    }
  }

  /**
   * The changes of an amending act that apply from one day.
   *
   * @param from the day. Null for the changes for which the data does not give one day.
   * @param changes how many changes apply from it
   * @param state the state on the day of a change that applies from {@code from}. Null if {@code
   *     from} is null.
   */
  record PartModel(@Nullable LocalDate from, int changes, @Nullable StateModel state) {

    static PartModel of(AmendingHistory.Part part) {
      var state = part.state();
      return new PartModel(
          part.from(), part.changes(), state == null ? null : StateModel.of(state));
    }
  }

  /**
   * How an act is cited and where it was published.
   *
   * @param celex its CELEX number
   * @param cited how it is cited, for example "2022/1190"
   * @param title its title, or null if the catalogue has none
   * @param titleLanguage the code of the language of the title
   * @param journal its place in the Official Journal, or null if the catalogue does not give it
   * @param eurLex its address on EUR-Lex
   */
  record ReferenceModel(
      String celex,
      String cited,
      @Nullable String title,
      @Nullable String titleLanguage,
      @Nullable JournalModel journal,
      String eurLex) {

    static ReferenceModel of(History.Reference reference) {
      var title = reference.title();
      var journal = reference.journal();
      return new ReferenceModel(
          reference.act().celex(),
          reference.cited(),
          title == null ? null : title.text(),
          title == null ? null : code(title.language().code()),
          journal == null ? null : JournalModel.of(journal),
          reference.eurLex().toString());
    }
  }

  /**
   * The place of an act in the Official Journal.
   *
   * @param series the series, for example L
   * @param number its number in the act-by-act Journal, or null for an act in an issue
   * @param issue the issue that it is in, or null in the act-by-act Journal
   * @param published the day the Journal published it
   * @param reference the reference, as the Journal cites it. For example, "OJ L 21, 24.1.2019".
   */
  record JournalModel(
      String series,
      @Nullable String number,
      @Nullable Integer issue,
      LocalDate published,
      String reference) {

    static JournalModel of(Publication.Journal journal) {
      return new JournalModel(
          journal.series(),
          journal.number(),
          journal.issue(),
          journal.published(),
          journal.reference());
    }
  }

  /**
   * When an act applies, as its dates tell.
   *
   * @param kind {@code from}: it applies from one day. {@code from_more_than_one_day}: its parts
   *     apply from different days. {@code set_by}: a provision sets the day, and the data does not
   *     give it. {@code in_force}: the data gives only the entry into force.
   * @param day the day from which it applies, or its entry into force for {@code in_force}. For
   *     {@code from_more_than_one_day}, the first of the days.
   * @param entryIntoForce whether {@code day} is also the entry into force, for {@code from}
   * @param days the days from which its parts apply, for {@code from_more_than_one_day}
   * @param dates its dates, each with the clause that sets it
   */
  record ApplyingModel(
      String kind,
      @Nullable LocalDate day,
      boolean entryIntoForce,
      List<StartModel> days,
      List<DateModel> dates) {

    static ApplyingModel of(Applying applying) {
      var dates = applying.dates().stream().map(DateModel::of).toList();
      return switch (applying) {
        case Applying.From from ->
            new ApplyingModel("from", from.day(), from.entryIntoForce(), List.of(), dates);
        case Applying.FromMoreThanOneDay parts ->
            new ApplyingModel(
                "from_more_than_one_day",
                parts.first(),
                false,
                parts.starts().stream().map(StartModel::of).toList(),
                dates);
        case Applying.SetBy _ -> new ApplyingModel("set_by", null, false, List.of(), dates);
        case Applying.InForce inForce ->
            new ApplyingModel("in_force", inForce.day(), false, List.of(), dates);
      };
    }
  }

  /**
   * A day from which an act, or a part of it, applies.
   *
   * @param day the day
   * @param entryIntoForce whether the day is the entry into force
   * @param forPart whether the day is for a part of the act
   */
  record StartModel(LocalDate day, boolean entryIntoForce, boolean forPart) {

    static StartModel of(Applying.Start start) {
      return new StartModel(start.day(), start.entryIntoForce(), start.forPart());
    }
  }

  /**
   * The amending acts between two days.
   *
   * @param textOnTheFirstDay whether the act has a text on the first day. If not, no acts are
   *     between the days.
   * @param amendingActs the CELEX numbers of the amending acts between the days, oldest first
   */
  record BetweenModel(boolean textOnTheFirstDay, List<String> amendingActs) {

    static BetweenModel of(History.Between between) {
      return new BetweenModel(
          between.textOnTheFirstDay(),
          between.acts().stream().map(each -> each.act().celex()).toList());
    }
  }

  /**
   * A corrigendum of the act.
   *
   * @param act how it is cited and where it was published
   * @param places the provisions that it corrects, in words
   */
  record CorrigendumModel(@JsonUnwrapped ReferenceModel act, List<String> places) {

    static CorrigendumModel of(History.Corrigendum corrigendum) {
      return new CorrigendumModel(ReferenceModel.of(corrigendum.reference()), corrigendum.places());
    }
  }

  /**
   * The state of an act on a day, with the facts that give it. A fact that does not belong to the
   * state is null.
   *
   * @param state the state, for example {@code not_applying}
   * @param endOfValidity the end of validity, for an act that is no longer in force
   * @param repealedBy the acts that repealed it
   * @param entryIntoForce its entry into force, for an act that is not in force yet. For an act
   *     that applies provisionally, null if Cellar does not give it.
   * @param appliesFrom the day from which it applies, if it applies from one day. For an act that
   *     applies provisionally, or that is not in force yet and applies provisionally later, the day
   *     from which it applies provisionally.
   * @param appliesInFullFrom the day from which the whole act applies, for an act that applies in
   *     part
   * @param notKnownBecause why the data does not tell the state
   * @param applying when the act applies, as its dates tell, for an act that is in force
   */
  record StateModel(
      String state,
      @Nullable LocalDate endOfValidity,
      List<String> repealedBy,
      @Nullable LocalDate entryIntoForce,
      @Nullable LocalDate appliesFrom,
      @Nullable LocalDate appliesInFullFrom,
      @Nullable String notKnownBecause,
      @Nullable ApplyingModel applying) {

    static StateModel of(LegalState state) {
      var name = code(state.state().name());
      return switch (state) {
        case LegalState.NoLongerInForce ended ->
            new StateModel(
                name,
                ended.endOfValidity(),
                ended.repealedBy().stream().map(ActIdentifier::celex).toList(),
                null,
                null,
                null,
                null,
                null);
        case LegalState.NotInForce before ->
            new StateModel(
                name,
                null,
                List.of(),
                before.entryIntoForce(),
                before.provisionallyFrom(),
                null,
                null,
                null);
        case LegalState.AppliesProvisionally provisional ->
            new StateModel(
                name,
                null,
                List.of(),
                provisional.entryIntoForce(),
                provisional.day(),
                null,
                null,
                null);
        case LegalState.NotApplying not ->
            new StateModel(
                name,
                null,
                List.of(),
                null,
                from(not.applying()),
                null,
                null,
                ApplyingModel.of(not.applying()));
        case LegalState.InPart part ->
            new StateModel(
                name,
                null,
                List.of(),
                null,
                null,
                part.inFullFrom(),
                null,
                ApplyingModel.of(part.applying()));
        case LegalState.Applies applies ->
            new StateModel(
                name,
                null,
                List.of(),
                null,
                from(applies.applying()),
                null,
                null,
                ApplyingModel.of(applies.applying()));
        case LegalState.NotKnown unknown ->
            new StateModel(
                name,
                null,
                List.of(),
                null,
                null,
                null,
                code(unknown.why().name()),
                unknown.applying() == null ? null : ApplyingModel.of(unknown.applying()));
      };
    }

    private static @Nullable LocalDate from(Applying applying) {
      return applying instanceof Applying.From one ? one.day() : null;
    }
  }

  /**
   * An amending act, as it stands on the day.
   *
   * @param act how it is cited and where it was published
   * @param state its state as a whole
   * @param applies how many of its changes apply
   * @param notApplying how many do not apply yet
   * @param notKnown how many have a state that the data does not tell
   * @param changes how many changes it makes to the text in the language
   * @param applying when it applies, as its dates tell. Null if the data has no dates of it.
   */
  record AmendingModel(
      @JsonUnwrapped ReferenceModel act,
      String state,
      int applies,
      int notApplying,
      int notKnown,
      int changes,
      @Nullable ApplyingModel applying) {

    static AmendingModel of(History.AmendingAct amending) {
      var stands = amending.stands();
      var applying = amending.applying();
      return new AmendingModel(
          ReferenceModel.of(amending.reference()),
          code(stands.state().name()),
          stands.applies(),
          stands.notApplying(),
          stands.notKnown(),
          amending.changes().size(),
          applying == null ? null : ApplyingModel.of(applying));
    }
  }
}
