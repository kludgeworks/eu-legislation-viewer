@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Difference" in the documentation of the API: its members, its links and its examples. --%>
<p>An occurrence of the text that changed between the two versions of a comparison. Its JSON Schema is
  <a class="mono" href="/api/schemas/v1/difference.schema.json">difference.schema.json</a>. If the comparison has no
  difference at the occurrence, the status is <span class="mono">404 Not Found</span>.</p>
<h4>Members</h4>
<dl class="api-members">
  <dt>eId</dt>
  <dd>The eId of the occurrence. For example, <span class="mono">art_3</span> or <span class="mono">anx/pnt_1.2</span>.</dd>
  <dt>kind</dt>
  <dd><span class="mono">inserted</span>: only the later version has the occurrence. <span class="mono">deleted</span>: only
    the earlier version has the occurrence. <span class="mono">changed</span>: the wording of the occurrence changed.</dd>
  <dt>occurrenceKind</dt>
  <dd>What the occurrence is. For example, <span class="mono">article</span>.</dd>
  <dt>num</dt>
  <dd>The number of the occurrence as printed. For example, <span class="mono">(a)</span>. Empty if it has none.</dd>
  <dt>inserted, deleted</dt>
  <dd>How many words the change inserted and deleted.</dd>
  <dt>parent</dt>
  <dd>The eId of the occurrence that holds the occurrence. Null for an outermost occurrence.</dd>
  <dt>section</dt>
  <dd>The eId of the occurrence with a title that holds the occurrence, as the <a href="#outline">outline</a> has them.</dd>
  <dt>tags, earlierTags</dt>
  <dd>The tags of the later text and of the earlier text: which acts gave the occurrence its form, and how.</dd>
  <dt>amendments</dt>
  <dd>The changes that the Publications Office records at the occurrence between the two versions, as in
    <a href="#amendments">Amendments</a>.</dd>
  <dt>madeBy</dt>
  <dd>Who made the difference. <span class="mono">acts</span> are the acts that made it, in the order that the
    texts include them. <span class="mono">candidates</span> are the acts of which one made it, where the data does
    not say which. Each act has <span class="mono">act</span>, <span class="mono">cited</span> and
    <span class="mono">journal</span>. <span class="mono">steps</span> are the acts in their steps, oldest first:
    <span class="mono">text</span> is the first day of the version that first includes the acts of the step,
    <span class="mono">modification</span> is what they did, and <span class="mono">forPart</span> are the acts of
    which a part applies in the step. Where no act made it, <span class="mono">modification</span> says what
    happened to the occurrence.</dd>
  <dt>applies</dt>
  <dd>From when the change of each act applies. An act with no known date has no entry. For
    <span class="mono">kind</span> <span class="mono">applies</span>, <span class="mono">when</span> is
    <span class="mono">from</span>, <span class="mono">fromMoreThanOneDay</span>,
    <span class="mono">setBy</span> or <span class="mono">inForce</span>, with <span class="mono">day</span>,
    <span class="mono">entryIntoForce</span> and, for more than one day, <span class="mono">starts</span>.
    <span class="mono">source</span> is which source gave the day: <span class="mono">cellar</span>,
    <span class="mono">clause_and_journal</span>, <span class="mono">text</span> or
    <span class="mono">not_confirmed</span>.
    <span class="mono">clause</span> is the provisions of the act that set the date,
    <span class="mono">amendedBy</span> the later acts that amended them, and <span class="mono">setBy</span> the
    later acts that set the day. For <span class="mono">kind</span> <span class="mono">corrects</span>, a
    corrigendum corrects the act <span class="mono">corrected</span> from the day <span class="mono">from</span>,
    and <span class="mono">firstIn</span> is the first day of the first text that has it.</dd>
  <dt>appeared</dt>
  <dd>The text where the change first appears, where no act is named: <span class="mono">text</span>, the first
    day of its version, and <span class="mono">consolidates</span>, the acts that the version includes. Null where
    an act is named.</dd>
  <dt>notApplying</dt>
  <dd>The change at the occurrence that does not apply on the later day of the law yet: its
    <span class="mono">act</span> and the <span class="mono">day</span>. Null where each change applies.</dd>
  <dt>before, after</dt>
  <dd>The plain text of the occurrence before and after the change.</dd>
  <dt>runs</dt>
  <dd>The runs of words, in order. <span class="mono">op</span> is <span class="mono">equal</span> for words in both
    versions, <span class="mono">insert</span> for words only in the later version, and
    <span class="mono">delete</span> for words only in the earlier version. <span class="mono">text</span> is the
    words. A line feed ends each paragraph, and each number and heading of an occurrence in the occurrence, except the last.</dd>
  <dt>shown</dt>
  <dd>The occurrence, as a block of the <a href="#text">text</a>. In its HTML, <span class="mono">ins</span> and
    <span class="mono">del</span> are around the words that changed. Its plain text is the text after the change.</dd>
</dl>
<h4>Links</h4>
<dl class="api-members">
  <dt>up</dt>
  <dd>The comparison.</dd>
  <dt>describedby</dt>
  <dd>The JSON Schema of the answer.</dd>
</dl>
@template.layout.apiExample(example = examples.of("comparisons/difference"))
