// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import dev.groknull.kludgeworks.eu.legislation.viewer.RuleBooks;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.LegalTexts;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.Outlines;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.model.TheTagsOfAText;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;

/**
 * The texts of the versions of an act, as the converter builds them from its samples (its fixtures
 * and their expected output, {@link LegalTexts}). A version without a sample has no built text, as
 * a version whose text the viewer has not built yet.
 */
public final class SampleTexts {
  private static final TheTagsOfAText TAGGING = RuleBooks.content(TheTagsOfAText.class);

  /**
   * The tags that {@link #of} has read, by the CELEX number of the version. Empty if the converter
   * has no sample. {@link TextTags} do not change.
   */
  private static final Map<String, Optional<TextTags>> TAGS = new ConcurrentHashMap<>();

  private SampleTexts() {}

  /**
   * Returns the tags of the texts of the versions of {@code act} that the converter has a sample
   * of, by version. The text of the version of {@code except} is left out, if it is given.
   */
  public static Map<Version, TextTags> of(Act act, @Nullable LocalDate except) {
    var texts = new LinkedHashMap<Version, TextTags>();
    for (var version : act.timeline().versions()) {
      if (version.date().equals(except)) {
        continue;
      }
      TAGS.computeIfAbsent(version.celex(), SampleTexts::tags)
          .ifPresent(tags -> texts.put(version, tags));
    }
    return texts;
  }

  private static Optional<TextTags> tags(String celex) {
    var file = "/" + celex + ".xml";
    if (LegalTexts.samples().noneMatch(sample -> sample.endsWith(file))) {
      return Optional.empty();
    }
    var text = LegalTexts.stored(celex);
    return Optional.of(TextTags.of(Outlines.of(text), TAGGING.of(text)));
  }
}
