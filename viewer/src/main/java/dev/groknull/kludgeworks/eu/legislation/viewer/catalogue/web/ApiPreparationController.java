// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web;

import dev.groknull.kludgeworks.eu.legislation.viewer.broadcast.Broadcast;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Act;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Acts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.PreparationChanged;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Texts;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version;
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.model.TheVersions;
import dev.groknull.kludgeworks.eu.legislation.viewer.ingest.Failure;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.EventStreams;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.OpenStreams;
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Requests;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * The preparation of an act in a language, in the API: the progress of the text of each of its
 * versions in the language, its changes as server-sent events, and trying again.
 *
 * <p>Reading a preparation asks for nothing. A request for a text starts the preparation ({@link
 * ApiTextController}).
 */
/*
 * A handler takes the address of its request as an ApiActAddress, which ApiActAddressResolver gives. The
 * check knows only the arguments that Spring gives.
 */
@SuppressWarnings("RequestMappingAnnotation")
@RestController
class ApiPreparationController {
  private static final Logger LOG = LoggerFactory.getLogger(ApiPreparationController.class);

  private static final String PREPARATION = ApiActResources.ACT + "/preparations/{language}";

  /** How long a stream lasts before the client connects again. */
  private static final Duration LASTS = Duration.ofMinutes(10);

  private final EventStreams<Followed> streams;
  private final Acts acts;
  private final Catalogued catalogued;
  private final Texts texts;
  private final TheVersions versions;
  private final PreparationModelAssembler assembler;

  ApiPreparationController(
      Acts acts,
      Catalogued catalogued,
      Texts texts,
      PreparationModelAssembler assembler,
      OpenStreams open,
      TheVersions versions) {
    this.acts = acts;
    this.versions = versions;
    this.catalogued = catalogued;
    this.texts = texts;
    this.assembler = assembler;
    this.streams = new EventStreams<>(open, LASTS, this::send);
  }

  /**
   * Returns the preparation of the act in the language {@code language}, for example {@code eng}:
   *
   * <ul>
   *   <li>{@code item}: the progress of the text of each version in the language, embedded, in date
   *       order. A text that is ready has {@code av:text}.
   *   <li>{@code up}: the act.
   *   <li>{@code av:events}: its changes, as server-sent events.
   *   <li>{@code av:retry}: tries again the texts that failed in a way that trying again may help.
   *       It is there only while such a text exists.
   * </ul>
   */
  @GetMapping(
      path = PREPARATION,
      produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  RepresentationModel<?> preparation(ApiActAddress address) {
    var act = found(address.act());
    return assembler.toModel(texts.preparation(act, in(act, address.language())));
  }

  /**
   * Tries again the texts that failed in a way that trying again may help, and answers 202 with the
   * preparation. Answers 409 if no such text exists.
   */
  @PostMapping(
      path = PREPARATION,
      produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<RepresentationModel<?>> retry(ApiActAddress address) {
    var act = found(address.act());
    var in = in(act, address.language());
    var preparation = texts.preparation(act, in);
    if (!preparation.retryable()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "No text failed in a way that trying again may help.");
    }
    texts.retry(act, in);
    LOG.info("Trying again the texts of {} in {} that failed, for the API", act.id(), in.code());
    return ResponseEntity.status(HttpStatus.ACCEPTED)
        .body(assembler.toModel(texts.preparation(act, in)));
  }

  /**
   * Returns the changes of the preparation, as server-sent events. Each event {@code preparation}
   * has the progress of the preparation, as JSON without links: when it started and settled, and
   * how many texts are ready, failed, being built and ahead in the queue. The client reads the
   * preparation for the links. When every text is built or failed, the event {@code settled} has
   * the progress, and the stream ends. The stream sends the preparation when the client connects,
   * and again each time it changes. It also ends after a while, and then the client connects again.
   */
  @GetMapping(path = PREPARATION + "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  SseEmitter events(ApiActAddress address) {
    var act = found(address.act());
    return streams.open(new Followed(act.id(), in(act, address.language())));
  }

  /** Sends the preparation that changed to each client that follows it. */
  @EventListener
  void on(Broadcast<PreparationChanged> broadcast) {
    var changed = broadcast.event();
    streams.changed(new Followed(changed.act(), changed.language())::equals);
  }

  /** Returns a failure as the API writes it. For example, {@code no-formex}. */
  static String code(Failure failure) {
    return failure.name().toLowerCase(Locale.ROOT).replace('_', '-');
  }

  private Act found(ActIdentifier celex) {
    return catalogued.api(celex);
  }

  /** Returns the language of the path, or throws not found if no version of the act is in it. */
  private Language in(Act act, Language language) {
    if (versions.in(act, language).isEmpty()) {
      throw Requests.notFound();
    }
    return language;
  }

  /**
   * Sends the progress of the preparation, as the event {@code preparation}, or {@code settled} if
   * it is settled. It reads the act again, because the act may have versions that it did not have
   * when the stream began.
   *
   * @return whether the preparation is settled
   */
  private boolean send(SseEmitter emitter, Followed followed) throws IOException {
    var preparation =
        texts.preparation(acts.find(followed.act()).orElseThrow(), followed.language());
    emitter.send(
        SseEmitter.event()
            .name(preparation.settled() ? "settled" : "preparation")
            .data(PreparationModel.of(preparation), MediaType.APPLICATION_JSON));
    return preparation.settled();
  }

  /**
   * A preparation, as the API shows it.
   *
   * @param language the language, by the EU's code. For example, {@code eng}.
   * @param started when a reader last had texts of it queued, or null if no reader had
   * @param settledAt when the last of those texts was built or failed. Null while it is being
   *     prepared, and when {@code started} is null.
   * @param ready how many texts are built
   * @param failed how many texts failed
   * @param converting how many texts are being built now
   * @param ahead about how many texts of all acts are ahead of its texts in the queue, while none
   *     of its texts is being built
   */
  record PreparationModel(
      String language,
      @Nullable Instant started,
      @Nullable Instant settledAt,
      int ready,
      int failed,
      int converting,
      int ahead) {

    static PreparationModel of(Preparation preparation) {
      return new PreparationModel(
          ApiActResources.code(preparation.language().code()),
          preparation.started(),
          preparation.settledAt(),
          preparation.ready(),
          preparation.failed(),
          preparation.running(),
          preparation.ahead());
    }
  }

  /**
   * The progress of the text of a version, as the API shows it.
   *
   * @param version where the version is among the versions: {@code oj}, or its date
   * @param celex the CELEX number of the document that holds the text
   * @param progress {@code waiting}, {@code converting}, {@code ready} or {@code failed}
   * @param attempt the attempt it is on, or the last attempt that failed while it waits. It is 0
   *     before the first attempt and once it is settled.
   * @param failure why it failed, as on the problem {@code text-failed}. Null unless it failed.
   * @param retryable whether trying again may help. Null unless it failed.
   */
  record Progress(
      String version,
      String celex,
      String progress,
      int attempt,
      @Nullable String failure,
      @Nullable Boolean retryable) {

    static Progress of(Version version, Text text) {
      var key = ApiActResources.key(version);
      return switch (text) {
        case Text.Waiting(var attempt) ->
            new Progress(key, version.celex(), "waiting", attempt, null, null);
        case Text.Converting(var attempt) ->
            new Progress(key, version.celex(), "converting", attempt, null, null);
        case Text.Ready _ -> new Progress(key, version.celex(), "ready", 0, null, null);
        case Text.Failed failed ->
            new Progress(
                key,
                version.celex(),
                "failed",
                0,
                code(failed.failure()),
                failed.failure().retryable());
      };
    }
  }

  /** The preparation of an act in a language that a stream follows. */
  private record Followed(ActIdentifier act, Language language) {}
}
