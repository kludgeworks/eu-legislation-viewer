@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Difference" in the documentation of the API: its members, its links and its examples. --%>
<p>An occurrence of the text that changed between the two versions of a comparison. Its JSON Schema is
  <a class="mono" href="/api/schemas/v1/difference.schema.json">difference.schema.json</a>. The address of a deleted
  difference has <span class="mono">deleted/</span> before the eId: the eId is that of the earlier text. If the comparison
  has no such difference, the status is <span class="mono">404 Not Found</span>.</p>
<h4 class="aspect">Members</h4>
<dl class="api-members">
  <dt class="name">eId</dt>
  <dd class="meaning">The eId of the occurrence. For example, <span class="mono">art_3</span> or <span class="mono">anx/pnt_1.2</span>.</dd>
  <dt class="name">kind</dt>
  <dd class="meaning"><span class="mono">inserted</span>: only the later version has the occurrence. <span class="mono">deleted</span>: only
    the earlier version has the occurrence. <span class="mono">changed</span>: the wording of the occurrence changed.</dd>
  <dt class="name">occurrenceKind</dt>
  <dd class="meaning">What the occurrence is. For example, <span class="mono">article</span>.</dd>
  <dt class="name">num</dt>
  <dd class="meaning">The number of the occurrence as printed. For example, <span class="mono">(a)</span>. Empty if it has none.</dd>
  <dt class="name">inserted, deleted</dt>
  <dd class="meaning">How many words the change inserted and deleted.</dd>
  <dt class="name">parent</dt>
  <dd class="meaning">The eId of the occurrence that holds the occurrence. Null for an outermost occurrence.</dd>
  <dt class="name">section</dt>
  <dd class="meaning">The eId of the occurrence with a title that holds the occurrence, as the <a href="#outline">outline</a> has them.
    A deleted occurrence with a title that the later text keeps as a kept deletion is not in the outline: its section is
    the section of the later text where it was.</dd>
  <dt class="name">tags, earlierTags</dt>
  <dd class="meaning">The tags of the later text and of the earlier text: which acts gave the occurrence its form, and how.</dd>
  <dt class="name">amendments</dt>
  <dd class="meaning">The changes that the Publications Office records at the occurrence between the two versions, as in
    <a href="#amendments">Amendments</a>.</dd>
  <dt class="name">madeBy</dt>
  <dd class="meaning">Who made the difference. <span class="mono">acts</span> are the acts that made it, in the order that the
    texts include them. <span class="mono">candidates</span> are the acts of which one made it, where the data does
    not say which. Each act has <span class="mono">act</span>, <span class="mono">cited</span> and
    <span class="mono">journal</span>. <span class="mono">steps</span> are the acts in their steps, oldest first:
    <span class="mono">text</span> is the first day of the version that first includes the acts of the step,
    <span class="mono">modification</span> is what they did, and <span class="mono">forPart</span> are the acts of
    which a part applies in the step. Where no act made it, <span class="mono">modification</span> says what
    happened to the occurrence.</dd>
  <dt class="name">applies</dt>
  <dd class="meaning">From when the change of each act applies. An act with no known date has no entry. For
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
  <dt class="name">appeared</dt>
  <dd class="meaning">The text where the change first appears, where no act is named: <span class="mono">text</span>, the first
    day of its version, and <span class="mono">consolidates</span>, the acts that the version includes. Null where
    an act is named.</dd>
  <dt class="name">notApplying</dt>
  <dd class="meaning">The change at the occurrence that does not yet apply on the later day of the law: its
    <span class="mono">act</span> and the <span class="mono">day</span>. Null where each change applies.</dd>
  <dt class="name">cells</dt>
  <dd class="meaning">The cells and the rows of the tables of the occurrence that are different, in order. For
    each one: <span class="mono">rowId</span> and <span class="mono">cellId</span>, the same as
    <span class="mono">cell</span> on the rows and the cells of the text; <span class="mono">column</span>, the
    words of the column head; <span class="mono">change</span>, <span class="mono">cell</span>,
    <span class="mono">value</span> or <span class="mono">wholeRow</span>; and
    <span class="mono">madeBy</span>, <span class="mono">applies</span>, <span class="mono">appeared</span> and
    <span class="mono">notApplying</span>, as for the occurrence.</dd>
  <dt class="name">before, after</dt>
  <dd class="meaning">The plain text of the occurrence before and after the change.</dd>
  <dt class="name">runs</dt>
  <dd class="meaning">The runs of words, in order. <span class="mono">op</span> is <span class="mono">equal</span> for words in the two
    versions, <span class="mono">insert</span> for words only in the later version, and
    <span class="mono">delete</span> for words only in the earlier version. <span class="mono">text</span> is the
    words. A line feed ends each paragraph, and each number and heading of an occurrence in the occurrence, but not the last.</dd>
  <dt class="name">shown</dt>
  <dd class="meaning">The occurrence, as a block of the <a href="#text">text</a>. In its HTML, <span class="mono">ins</span> and
    <span class="mono">del</span> are around the words that changed. Its plain text is the text after the change.</dd>
</dl>
<h4 class="aspect">Links</h4>
<dl class="api-members">
  <dt class="name">up</dt>
  <dd class="meaning">The comparison.</dd>
  <dt class="name">describedby</dt>
  <dd class="meaning">The JSON Schema of the answer.</dd>
</dl>
@template.site.apiExample(example = examples.of("comparisons/difference"))
