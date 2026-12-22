// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amended;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Amendment;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Citations;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Publication;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributed;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attribution;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Attributions;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ComparedTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Comparisons;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.DifferenceId;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Ends;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Summary;
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.WhoMadeAChange;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.PublicText;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import java.net.URI;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.mediatype.hal.HalLinkRelation;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * The comparisons of an act in the API: how its text in a language differs between two dates, and
 * each difference. A comparison is under its act, which links to its lookup ({@link
 * ActComparisonLinks}).
 *
 * <ul>
 *   <li>The lookup takes any two days and redirects, with 303, to the canonical comparison: the
 *       first days of the versions whose texts show the law on those days in the language, as the
 *       Compare page compares them. The address keeps a day that is not the first day of its
 *       version.
 *   <li>A comparison gives each fact that the Compare page shows: the amending acts between the two
 *       texts, and for each difference who made it and from when each change applies.
 *   <li>A comparison is of the texts of two versions. While a text is not ready, the answer is 202,
 *       with {@code Retry-After}. A request starts the preparation of the act in the language, as
 *       the compare page does.
 *   <li>With an amending act, the comparison is of the version that integrates the act with the
 *       version before it: the wording just before the act's changes against the wording just
 *       after.
 * </ul>
 */
/*
 * A handler takes the comparison of its address as an ApiComparisonAddress, which
 * ApiComparisonAddressResolver gives. The check knows only the arguments that Spring gives.
 */
@SuppressWarnings("RequestMappingAnnotation")
@RestController
@RequestMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
class ApiComparisonController {
  private static final Logger LOG = LoggerFactory.getLogger(ApiComparisonController.class);

  /** The path of the comparisons of an act, under the act. */
  private static final String COMPARISONS = "/api/acts/{celex}/comparisons";

  private static final String COMPARISON = COMPARISONS + "/{from}..{to}/texts/{language}";

  /** The relation of a difference, which the viewer's CURIE documents. */
  static final HalLinkRelation DIFFERENCE = HalLinkRelation.curied("av", "difference");

  /** How long a client waits before it asks again for a comparison whose texts are not ready. */
  private static final Duration RETRY_AFTER = Duration.ofSeconds(5);

  /** The kind of an applicability that the dates of an amending act tell. */
  private static final String APPLIES = "applies";

  private final ComparedTexts compared;
  private final Comparisons comparisons;
  private final ComparisonModelAssembler assembler;
  private final ComparisonPreparingModelAssembler preparingAssembler;
  private final DifferenceModelAssembler differenceAssembler;
  private final ComparisonLinks links;

  ApiComparisonController(
      ComparedTexts compared,
      Comparisons comparisons,
      ComparisonModelAssembler assembler,
      ComparisonPreparingModelAssembler preparingAssembler,
      DifferenceModelAssembler differenceAssembler,
      ComparisonLinks links) {
    this.compared = compared;
    this.comparisons = comparisons;
    this.assembler = assembler;
    this.preparingAssembler = preparingAssembler;
    this.differenceAssembler = differenceAssembler;
    this.links = links;
  }

  /**
   * Redirects to the comparison of the act's text in {@code language}, for example {@code eng},
   * between the law on {@code from} and the law on {@code to}. The comparison is at the first days
   * of the versions whose texts show the law on the two days. The address keeps a day that is not
   * the first day of its version, as {@code fromDay} or {@code toDay}. With {@code amendingAct},
   * the comparison is limited to the changes of that act, which must be between the two versions.
   *
   * <p>Returns 400 if a parameter is missing or {@code from} is after {@code to}, and 404 if the
   * act has no version in the language on one of the dates.
   */
  @GetMapping(COMPARISONS)
  ResponseEntity<Void> lookup(
      @PathVariable ActIdentifier celex,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          @Nullable LocalDate from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
          @Nullable LocalDate to,
      @RequestParam(required = false) @Nullable String language,
      @RequestParam(required = false) @Nullable String amendingAct) {
    if (from == null || to == null || language == null) {
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "A comparison needs from, to and language.");
    }
    if (from.isAfter(to)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "From is after to.");
    }
    var versions =
        compared
            .shownOn(celex, Requests.language(language), from, to)
            .orElseThrow(Requests::notFound);
    var address =
        ApiComparisonAddress.on(
            celex,
            versions.from().date(),
            versions.to().date(),
            Requests.language(language),
            from,
            to);
    return ResponseEntity.status(HttpStatus.SEE_OTHER)
        .location(URI.create(links.at(address, amendingAct, IanaLinkRelations.SELF).getHref()))
        .build();
  }

  /**
   * Returns the comparison of the act's text in {@code language} between the versions that start on
   * {@code from} and on {@code to}:
   *
   * <ul>
   *   <li>The two days of the law that it is of, and the amending acts between the two texts.
   *   <li>{@code item}: each difference, embedded, in the order of the later text, with who made it
   *       and from when each change applies. Each links to the difference whole.
   *   <li>{@code up}: the act.
   *   <li>{@code av:difference}: a difference by its path ({@link DifferenceId#path}), a URI
   *       template.
   * </ul>
   *
   * <p>Returns 404 if the dates are not the first days of two versions in the language, in order,
   * if a day of the law is not a day that its version shows, if the amending act is not between
   * them, or if a text could not be built.
   */
  @GetMapping(COMPARISON)
  ResponseEntity<RepresentationModel<?>> comparison(
      ApiComparisonAddress address, @RequestParam(required = false) @Nullable String amendingAct) {
    var ends = ends(address, amendingAct);
    var prepared = compared.prepared(ends);
    var found =
        switch (prepared.texts()) {
          case Ends.Built _ -> compared.attributed(prepared, day(address, prepared));
          case Ends.NotBuiltYet _ -> null;
          case Ends.Failed _ -> throw Requests.notFound();
        };
    if (found == null) {
      return ResponseEntity.status(HttpStatus.ACCEPTED)
          .header(HttpHeaders.RETRY_AFTER, Long.toString(RETRY_AFTER.toSeconds()))
          .body(preparingAssembler.toModel(address, amendingAct));
    }
    var attributed = found.orElseThrow(Requests::notFound);
    LOG.info(
        "Comparison of {} from {} to {} in {} for the API: {} differences",
        ends.act().id(),
        ends.earlier().date(),
        ends.later().date(),
        ends.language().code(),
        attributed.each().size());
    return ResponseEntity.ok(
        assembler.toModel(
            address, prepared, attributed, compared.amendingActs(prepared, address.later())));
  }

  /**
   * Returns the difference of the comparison that the rest of the path names, with its occurrence
   * whole and with its edits. The rest of the path is the path of the difference ({@link
   * DifferenceId#path}): the eId of its occurrence, for example {@code anx/pnt_1.2}, after {@code
   * deleted/} for a deleted occurrence. Returns 404 if the comparison has no such difference. It
   * links to the comparison, {@code up}, and to its JSON Schema, {@code describedby}.
   */
  @GetMapping(COMPARISON + "/differences/{*difference}")
  RepresentationModel<?> difference(
      ApiComparisonAddress address,
      @PathVariable("difference") String path,
      @RequestParam(required = false) @Nullable String amendingAct) {
    var id = DifferenceId.ofPath(path.substring(1));
    var prepared = compared.prepared(ends(address, amendingAct));
    if (!(prepared.texts() instanceof Ends.Built built)) {
      throw Requests.notFound();
    }
    var attributed =
        compared.attributed(prepared, day(address, prepared)).orElseThrow(Requests::notFound);
    var difference =
        attributed.each().stream()
            .filter(each -> id.identifies(each.difference()))
            .findFirst()
            .orElseThrow(Requests::notFound);
    // The comparison keeps an annex inserted whole apart: the difference by itself has it whole.
    var whole =
        comparisons.difference(built.before(), built.after(), id).orElseThrow(Requests::notFound);
    return differenceAssembler.toModel(
        address, amendingAct, prepared, difference, whole, attributed.amended());
  }

  /**
   * Returns what a canonical address asks for, or throws not found. A day of the law in the address
   * must be a day that its version shows.
   */
  private Ends ends(ApiComparisonAddress address, @Nullable String amendingAct) {
    var ends =
        compared
            .ends(address.act(), address.language(), address.from(), address.to(), amendingAct)
            .orElseThrow(Requests::notFound);
    if (address.fromDay() != null || address.toDay() != null) {
      var shown =
          compared
              .shownOn(address.act(), address.language(), address.earlier(), address.later())
              .orElseThrow(Requests::notFound);
      if ((address.fromDay() != null && !shown.from().equals(ends.from()))
          || (address.toDay() != null && !shown.to().equals(ends.to()))) {
        throw Requests.notFound();
      }
    }
    return ends;
  }

  /**
   * Returns the later day of the law, to find the changes that do not apply on it yet. A comparison
   * that is limited to one act has none: it is of the two texts of the changes of the act.
   */
  private static @Nullable LocalDate day(ApiComparisonAddress address, Ends ends) {
    return ends.only() == null ? address.later() : null;
  }

  /**
   * A comparison whose texts are not built yet, as the API shows it.
   *
   * @param from the first day of the earlier version
   * @param to the first day of the later version
   * @param language the language, by the EU's code
   */
  record Preparing(LocalDate from, LocalDate to, String language) {

    static Preparing of(ApiComparisonAddress address) {
      return new Preparing(address.from(), address.to(), code(address.language().code()));
    }
  }

  /**
   * A comparison, as the API shows it.
   *
   * @param from the first day of the earlier version
   * @param to the first day of the later version
   * @param fromDay the earlier day of the law that the comparison is of
   * @param toDay the later day of the law that the comparison is of
   * @param language the language, by the EU's code. For example, {@code eng}.
   * @param amendingAct the act whose changes it is limited to, or null
   * @param withoutPreamble the text that has no preamble while the other has one, {@code earlier}
   *     or {@code later}. The preamble is then not compared. Null if both or neither have one.
   * @param amendingActs the amending acts between the two texts, in the order that the texts
   *     include them
   * @param madeBy the one act that made every difference, or null
   */
  record ComparisonModel(
      LocalDate from,
      LocalDate to,
      LocalDate fromDay,
      LocalDate toDay,
      String language,
      @Nullable String amendingAct,
      @Nullable String withoutPreamble,
      List<ActModel> amendingActs,
      @Nullable String madeBy) {

    ComparisonModel {
      amendingActs = List.copyOf(amendingActs);
    }

    static ComparisonModel of(
        ApiComparisonAddress address,
        Ends ends,
        Attributions.Compared attributed,
        List<ActIdentifier> between,
        Citations citations) {
      var only = ends.only();
      var without = attributed.comparison().withoutPreamble();
      var by = Summary.of(attributed.each()).by();
      return new ComparisonModel(
          address.from(),
          address.to(),
          address.earlier(),
          address.later(),
          code(ends.language().code()),
          only == null ? null : only.celex(),
          without == null ? null : code(without.name()),
          between.stream().map(each -> ActModel.of(ends.act(), each, citations)).toList(),
          by == null ? null : by.celex());
    }
  }

  /**
   * An act that a comparison names, as the API shows it.
   *
   * @param act its CELEX number
   * @param cited how the Official Journal cites it. For example, {@code 2019/103}.
   * @param journal its reference in the Official Journal. For example, {@code OJ L 21, 24.1.2019}.
   *     Null where Cellar does not say.
   */
  record ActModel(String act, String cited, @Nullable String journal) {

    static ActModel of(Act act, ActIdentifier each, Citations citations) {
      return new ActModel(
          each.celex(),
          citations.cited(act, each),
          act.publication(each)
              .map(Publication::journal)
              .map(Publication.Journal::reference)
              .orElse(null));
    }
  }

  /**
   * A difference, as a comparison lists it.
   *
   * @param eId the eId of its occurrence
   * @param kind {@code inserted}, {@code deleted} or {@code changed}
   * @param occurrenceKind the kind of its occurrence in legal-text. For example, {@code article}.
   * @param num the number of its occurrence, as written. For example, {@code (a)}. Empty if none.
   * @param inserted how many words it inserted
   * @param deleted how many words it deleted
   * @param parent the eId of the occurrence that it is in, or null for an outermost occurrence
   * @param section the eId of the occurrence with a rank that it is in, as the outline nests them.
   *     For a deleted occurrence with a rank that the later text keeps as a kept deletion, the
   *     section of the later text where it stood.
   * @param tags the tags of the later text that tell which acts put the occurrence in its form, and
   *     how
   * @param earlierTags the same, in the earlier text
   * @param amendments the amendments that Cellar records at the occurrence between the two versions
   * @param madeBy who made the difference
   * @param applies from when the change of each act of {@code madeBy} applies. An act whose date is
   *     not known has no entry.
   * @param appeared the text where the change first appears, where no act is named. Null where an
   *     act is named, or where nothing shows where it appears.
   * @param notApplying the change at the occurrence that does not apply on the later day of the law
   *     yet. Null where each change applies.
   * @param cells per-cell and per-row attributions for differing tables in this difference, in
   *     order
   */
  record DifferenceSummary(
      String eId,
      String kind,
      String occurrenceKind,
      String num,
      int inserted,
      int deleted,
      @Nullable String parent,
      @Nullable String section,
      List<TagModel> tags,
      List<TagModel> earlierTags,
      List<AmendmentModel> amendments,
      AttributionModel madeBy,
      List<ApplicabilityModel> applies,
      @Nullable AppearedModel appeared,
      @Nullable NotApplyingModel notApplying,
      List<CellAttributionModel> cells) {

    DifferenceSummary {
      tags = List.copyOf(tags);
      earlierTags = List.copyOf(earlierTags);
      amendments = List.copyOf(amendments);
      applies = List.copyOf(applies);
      cells = List.copyOf(cells);
    }

    static DifferenceSummary of(
        Act act, Attributed attributed, Amended amended, Citations citations) {
      var difference = attributed.difference();
      var appeared = attributed.made().appeared();
      var notApplying = attributed.made().notApplying();
      return new DifferenceSummary(
          difference.eId(),
          code(difference.kind().name()),
          difference.occurrence().kind(),
          difference.occurrence().num(),
          difference.inserted(),
          difference.deleted(),
          difference.where().parent(),
          difference.where().section(),
          difference.tags().later().stream().map(TagModel::of).toList(),
          difference.tags().earlier().stream().map(TagModel::of).toList(),
          amended.of(difference.eId(), difference.kind() != Difference.Kind.CHANGED).stream()
              .map(amendment -> AmendmentModel.of(act, amendment, citations))
              .toList(),
          AttributionModel.of(act, attributed.made().attribution(), difference, citations),
          attributed.made().applies().stream().map(ApplicabilityModel::of).toList(),
          appeared == null ? null : AppearedModel.of(act, appeared, citations),
          notApplying == null
              ? null
              : new NotApplyingModel(
                  ActModel.of(act, notApplying.act(), citations), notApplying.day()),
          attributed.cells().stream()
              .map(cell -> CellAttributionModel.of(act, cell, citations))
              .toList());
    }
  }

  /**
   * Who made a difference, as the API shows it.
   *
   * @param acts the acts that made it, in the order that the texts include them. Empty where no act
   *     is known.
   * @param candidates the acts of which one made it, where it is not known which. Empty where the
   *     act is known, or where nothing names an act.
   * @param steps the acts in their steps, oldest first
   * @param modification what happened to the occurrence, where no act is known: {@code inserted},
   *     {@code deleted} or {@code amended}. Null where an act is known.
   */
  record AttributionModel(
      List<ActModel> acts,
      List<ActModel> candidates,
      List<StepModel> steps,
      @Nullable String modification) {

    AttributionModel {
      acts = List.copyOf(acts);
      candidates = List.copyOf(candidates);
      steps = List.copyOf(steps);
    }

    static AttributionModel of(
        Act act, Attribution attribution, Difference difference, Citations citations) {
      return of(act, attribution, difference.modificationWithoutAnAct(), citations);
    }

    /**
     * Returns who made a change, where {@code withoutAnAct} is what happened if no act is named
     * ({@link WhoMadeAChange#modificationWithoutAnAct}).
     */
    static AttributionModel of(
        Act act, Attribution attribution, Modification withoutAnAct, Citations citations) {
      return new AttributionModel(
          attribution.acts().stream().map(each -> ActModel.of(act, each, citations)).toList(),
          attribution.candidates().stream().map(each -> ActModel.of(act, each, citations)).toList(),
          attribution.steps().stream().map(StepModel::of).toList(),
          attribution.acts().isEmpty() ? withoutAnAct.word() : null);
    }
  }

  /**
   * One step of the changes of an occurrence, as the API shows it.
   *
   * @param text the first day of the version whose text first includes the acts of the step
   * @param acts the CELEX numbers of the acts that the text of the step first includes. Where the
   *     acts tag the same occurrence or the same cell, they changed it together. In the line of an
   *     occurrence with tables, the acts of one step can each have changed a different cell.
   * @param modification what the acts did to the occurrence. For example, {@code replaced}.
   * @param forPart the acts of the step that an earlier text included already: a part of each
   *     applies in the step
   */
  record StepModel(LocalDate text, List<String> acts, String modification, List<String> forPart) {

    StepModel {
      acts = List.copyOf(acts);
      forPart = List.copyOf(forPart);
    }

    static StepModel of(Attribution.Step step) {
      return new StepModel(
          step.version().date(),
          step.acts().stream().map(ActIdentifier::celex).toList(),
          step.modification().word(),
          step.acts().stream().filter(step.forPart()::contains).map(ActIdentifier::celex).toList());
    }
  }

  /** From when the change of an act applies, as the API shows it. */
  sealed interface ApplicabilityModel {

    static ApplicabilityModel of(Applicability applicability) {
      return switch (applicability) {
        case Applicability.Applies applies -> AppliesModel.of(applies);
        case Applicability.Corrects corrects ->
            new CorrectsModel(
                "corrects",
                corrects.act().celex(),
                corrects.corrected().celex(),
                corrects.from(),
                corrects.firstIn());
      };
    }
  }

  /**
   * The change of an amending act applies as the dates of the act tell.
   *
   * @param kind the word "applies"
   * @param act the CELEX number of the amending act
   * @param when how its dates tell it: {@code from} one day, {@code fromMoreThanOneDay}, {@code
   *     setBy} a clause with no day, or {@code inForce} with no day of application
   * @param day the day. For more than one day, the first day from which a part applies. Null for
   *     {@code setBy}.
   * @param entryIntoForce whether {@code day} is only its entry into force
   * @param source which source gave {@code day}: {@code cellar}, {@code clause_and_journal}, {@code
   *     text} or {@code not_confirmed}. If two or more dates of the act have the day, the least
   *     certain of their sources. Null if no date of the act has the day.
   * @param starts each day from which a part applies, for {@code fromMoreThanOneDay}. Else empty.
   * @param clause the provisions of the act that set its dates. For example, {@code Article 2}.
   *     Empty where Cellar does not say.
   * @param amendedBy the CELEX numbers of the later acts that amended those provisions
   * @param setBy the CELEX numbers of the later acts that set the day that those provisions left to
   *     them
   */
  record AppliesModel(
      String kind,
      String act,
      String when,
      @Nullable LocalDate day,
      boolean entryIntoForce,
      @Nullable String source,
      List<StartModel> starts,
      List<String> clause,
      List<String> amendedBy,
      List<String> setBy)
      implements ApplicabilityModel {

    AppliesModel {
      starts = List.copyOf(starts);
      clause = List.copyOf(clause);
      amendedBy = List.copyOf(amendedBy);
      setBy = List.copyOf(setBy);
    }

    static AppliesModel of(Applicability.Applies applies) {
      var clause = applies.clause().stream().map(ActDate.Provision::cited).toList();
      var amendedBy = applies.amendedBy().stream().map(ActIdentifier::celex).toList();
      var setBy = applies.setBy().stream().map(ActIdentifier::celex).toList();
      var act = applies.act().celex();
      var dates = applies.applying().dates();
      return switch (applies.applying()) {
        case Applying.From from ->
            new AppliesModel(
                APPLIES,
                act,
                "from",
                from.day(),
                from.entryIntoForce(),
                source(dates, from.day()),
                List.of(),
                clause,
                amendedBy,
                setBy);
        case Applying.FromMoreThanOneDay parts ->
            new AppliesModel(
                APPLIES,
                act,
                "fromMoreThanOneDay",
                parts.first(),
                false,
                source(dates, parts.first()),
                parts.starts().stream()
                    .map(each ->
                        new StartModel(
                            each.day(),
                            each.entryIntoForce(),
                            each.forPart(),
                            source(dates, each.day())))
                    .toList(),
                clause,
                amendedBy,
                setBy);
        case Applying.SetBy _ ->
            new AppliesModel(
                APPLIES, act, "setBy", null, false, null, List.of(), clause, amendedBy, setBy);
        case Applying.InForce inForce ->
            new AppliesModel(
                APPLIES,
                act,
                "inForce",
                inForce.day(),
                true,
                source(dates, inForce.day()),
                List.of(),
                clause,
                amendedBy,
                setBy);
      };
    }

    /** Returns the least certain source of the dates in {@code dates} that have {@code day}. */
    private static @Nullable String source(List<ActDate> dates, LocalDate day) {
      return ActDate.Source.on(dates, day).map(source -> code(source.name())).orElse(null);
    }
  }

  /**
   * A day from which a part of an act applies.
   *
   * @param day the day
   * @param entryIntoForce whether the day is only its entry into force
   * @param forPart whether each of its dates on that day is for a part
   * @param source which source gave the day, as {@link AppliesModel#source} tells it
   */
  record StartModel(
      LocalDate day, boolean entryIntoForce, boolean forPart, @Nullable String source) {}

  /**
   * A corrigendum corrects its act from the start.
   *
   * @param kind the word "corrects"
   * @param act the CELEX number of the corrigendum
   * @param corrected the CELEX number of the act that it corrects
   * @param from the earliest day from which the corrected act applies, else its entry into force.
   *     Null where the act has no dated day.
   * @param firstIn the first day of the first text between the two versions that has the
   *     corrigendum. Null where none has it.
   */
  record CorrectsModel(
      String kind,
      String act,
      String corrected,
      @Nullable LocalDate from,
      @Nullable LocalDate firstIn)
      implements ApplicabilityModel {}

  /**
   * The text where a change that no act is known to have made first appears.
   *
   * @param text the first day of the version of the text
   * @param consolidates the acts that the version includes
   */
  record AppearedModel(LocalDate text, List<ActModel> consolidates) {

    AppearedModel {
      consolidates = List.copyOf(consolidates);
    }

    static AppearedModel of(Act act, Attributed.Appeared appeared, Citations citations) {
      return new AppearedModel(
          appeared.version().date(),
          appeared.consolidates().stream().map(each -> ActModel.of(act, each, citations)).toList());
    }
  }

  /**
   * A change that does not apply on the later day of the law yet: a prospective amendment.
   *
   * @param act the act of the change
   * @param day the later day of the law
   */
  record NotApplyingModel(ActModel act, LocalDate day) {}

  /**
   * Attribution of one changed cell or whole row in a differing table, as the API shows it.
   *
   * @param rowId shared-text row id ({@code t{t}-r{r}} or {@code del-t{t}-r{r}})
   * @param cellId shared-text cell or row id matching {@code cell} on the shown table element
   * @param column resolved column header wording, or null if none (for example, whole row)
   * @param change {@code cell}, {@code value}, or {@code wholeRow}
   * @param madeBy who made the change(s) to this cell or row
   * @param applies from when the change of each act applies
   * @param appeared the text where an unmarked change first appears, or null
   * @param notApplying prospective act not applying on the day yet, or null
   */
  record CellAttributionModel(
      String rowId,
      String cellId,
      @Nullable String column,
      String change,
      AttributionModel madeBy,
      List<ApplicabilityModel> applies,
      @Nullable AppearedModel appeared,
      @Nullable NotApplyingModel notApplying) {

    CellAttributionModel {
      applies = List.copyOf(applies);
    }

    static CellAttributionModel of(Act act, Attributed.CellAttribution cell, Citations citations) {
      var appeared = cell.made().appeared();
      var notApplying = cell.made().notApplying();
      var changeWord =
          switch (cell.change()) {
            case CELL -> "cell";
            case VALUE -> "value";
            case WHOLE_ROW -> "wholeRow";
          };
      return new CellAttributionModel(
          cell.rowId(),
          cell.cellId(),
          cell.column(),
          changeWord,
          AttributionModel.of(
              act,
              cell.made().attribution(),
              WhoMadeAChange.modificationWithoutAnAct(cell.kind()),
              citations),
          cell.made().applies().stream().map(ApplicabilityModel::of).toList(),
          appeared == null ? null : AppearedModel.of(act, appeared, citations),
          notApplying == null
              ? null
              : new NotApplyingModel(
                  ActModel.of(act, notApplying.act(), citations), notApplying.day()));
    }
  }

  /**
   * A difference whole, as the API shows it.
   *
   * @param difference what the comparison lists of it
   * @param wording the plain text of its occurrence before and after the change, and the runs of
   *     words that stayed, went in and went out
   * @param shown its occurrence, with its edits, in the public model. In its HTML, inserted words
   *     are in {@code ins} and deleted words in {@code del}. Its plain text is the text after the
   *     change.
   */
  record DifferenceModel(
      @JsonUnwrapped DifferenceSummary difference,
      @JsonUnwrapped PublicText.Edited wording,
      PublicText.Occurrence shown) {}

  /**
   * A tag, as the API shows it. For example, ▼M20.
   *
   * @param act the CELEX number of the amending act
   * @param modification what the act did: replaced, inserted, deleted or renumbered
   * @param in the eId of the enclosing occurrence that the act put in its form whole, or null for a
   *     tag of the occurrence itself
   */
  record TagModel(String act, String modification, @Nullable String in) {

    static TagModel of(Difference.Tag tag) {
      return new TagModel(tag.act(), tag.modification().word(), tag.in());
    }
  }

  /**
   * An amendment that Cellar records at an occurrence, as the API shows it.
   *
   * @param act the CELEX number of the amending act
   * @param cited how the Official Journal cites the amending act. For example, {@code 2019/103}.
   * @param location where it acts, as Cellar codes it
   * @param role what it did. For example, {@code replacement}.
   * @param from the day it applies from, as Cellar has it, or null where Cellar has none
   */
  record AmendmentModel(
      String act, String cited, String location, String role, @Nullable LocalDate from) {

    static AmendmentModel of(Act act, Amendment amendment, Citations citations) {
      return new AmendmentModel(
          amendment.act().celex(),
          citations.cited(act, amendment.act()),
          amendment.location().code(),
          code(amendment.role().name()),
          amendment.from());
    }
  }

  private static String code(String text) {
    return text.toLowerCase(Locale.ROOT);
  }
}
