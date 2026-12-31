// SPDX-License-Identifier: MIT
package dev.kludgeworks.eulaw.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import dev.kludgeworks.eulaw.content.AttributeValues.EmphasisKind;
import dev.kludgeworks.eulaw.content.AttributeValues.OccurrenceKind;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Tests the names that the legal-text JSON has. */
class NameTest {
  @Test
  void readsTheNameOfAnElement() {
    assertThat(Name.of("footnoteRef")).isEqualTo(ElementName.FOOTNOTE_REF);
    assertThat(Name.of("diff:ins")).isEqualTo(Mark.INS);
    assertThat(Name.of("m:math")).isEqualTo(MathName.MATH);
  }

  @Test
  void keepsTheLabelAndTheNumberApart() {
    assertThat(Name.of("num")).isEqualTo(ElementName.NUM);
    assertThat(Name.of("number")).isEqualTo(ElementName.NUMBER);
  }

  @Test
  void refusesAnElementThatLegalTextDoesNotHave() {
    assertThatIllegalArgumentException().isThrownBy(() -> Name.of("th"));
    assertThatIllegalArgumentException().isThrownBy(() -> Name.of("diff:th"));
  }

  @Test
  void readsTheNameOfAnAttribute() {
    assertThat(AttributeKey.of(ElementName.P, "xml:lang")).isEqualTo(AttributeName.XML_LANG);
    assertThat(AttributeKey.of(ElementName.TD, "cell")).isEqualTo(MarkAttribute.CELL);
  }

  @Test
  void readsTheAttributesOfOtherVocabularies() {
    assertThat(AttributeKey.of(MathName.MATH, "display"))
        .isEqualTo(new ForeignAttribute("display"));
    assertThat(AttributeKey.of(ElementName.LEGAL_TEXT, "xsi:schemaLocation"))
        .isEqualTo(new ForeignAttribute("xsi:schemaLocation"));
  }

  @Test
  void refusesAnAttributeThatLegalTextDoesNotHave() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> AttributeKey.of(ElementName.P, "display"));
  }

  @Test
  void readsTheValueOfAnAttribute() {
    assertThat(EmphasisKind.of("strike")).isEqualTo(EmphasisKind.STRIKE);
    assertThatIllegalArgumentException().isThrownBy(() -> EmphasisKind.of("blink"));
  }

  @Test
  void readsAnElementBackFromJson() {
    var json = JsonMapper.shared();
    var formula = Elements.element("m:math", Map.of("display", "block"), List.of(), "x");
    var occurrence =
        Elements.element(
            "occurrence", Map.of("kind", "article", "diff:earlier", "true"), List.of(formula), "");

    var written = json.writeValueAsString(occurrence);
    assertThat(json.readValue(written, Element.class)).isEqualTo(occurrence);
  }

  @Test
  void givesTheValueOfAnAttributeAsItsType() {
    var article = Elements.element("occurrence", Map.of("kind", "article"), List.of(), "");
    assertThat(article.attribute(OccurrenceKind.KIND_KEY)).isEqualTo(OccurrenceKind.ARTICLE);

    var paragraph = Elements.element("p", Map.of(), List.of(), "");
    assertThat(paragraph.attribute(OccurrenceKind.KIND_KEY)).isNull();
  }

  @Test
  void refusesAValueOfAnotherType() {
    var list = Elements.element("list", Map.of("kind", "alpha"), List.of(), "");
    assertThatIllegalArgumentException().isThrownBy(() -> list.attribute(OccurrenceKind.KIND_KEY));
  }

  @Test
  void tellsWhetherAnAttributeIsTrue() {
    var heading = Elements.element("tr", Map.of("header", "true"), List.of(), "");
    var row = Elements.element("tr", Map.of(), List.of(), "");
    assertThat(heading.is(FlagName.HEADER)).isTrue();
    assertThat(row.is(FlagName.HEADER)).isFalse();
  }
}
