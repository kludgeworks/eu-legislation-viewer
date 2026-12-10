@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Text" in the documentation of the API: its members, its links and its examples. --%>
<p>The text of a version in one language. Its JSON Schema is
  <a class="mono" href="/api/schemas/v1/text.schema.json">text.schema.json</a>.</p>
<p>The viewer makes a text the first time that someone asks for it. Until the text is ready, the answer is
  <span class="mono">202 Accepted</span>. See <a href="#waiting">Waiting</a>. If the viewer cannot make the text, the
  answer is the problem <a class="mono" href="#text-failed">text-failed</a>.</p>
<h4 class="aspect">Members</h4>
<dl class="api-members">
  <dt class="name">version</dt>
  <dd class="meaning">Where the version is in the versions: <span class="mono">oj</span>, or its date.</dd>
  <dt class="name">celex</dt>
  <dd class="meaning">The CELEX number of the document that holds the text.</dd>
  <dt class="name">language</dt>
  <dd class="meaning">The language, by the EU's code. For example, <span class="mono">eng</span>.</dd>
  <dt class="name">text</dt>
  <dd class="meaning">The text, in its parts, as the Official Journal prints it: <span class="mono">title</span>,
    <span class="mono">preamble</span>, <span class="mono">body</span>, <span class="mono">conclusions</span>,
    <span class="mono">annexes</span> and <span class="mono">footnotes</span>. A part that the text does not have is not in
    the answer. <span class="mono">title</span> is running text. <span class="mono">footnotes</span> is a list of
    footnotes, each with its <span class="mono">eId</span>, its <span class="mono">marker</span> and its blocks. Each
    other part is a list of blocks.</dd>
</dl>
<h4 class="aspect">Links</h4>
<dl class="api-members">
  <dt class="name">up</dt>
  <dd class="meaning">The version.</dd>
  <dt class="name">alternate</dt>
  <dd class="meaning">The text in each other language of the version. The <span class="mono">hreflang</span> of the link gives the
    language.</dd>
  <dt class="name">av:outline</dt>
  <dd class="meaning">The <a href="#outline">outline</a> of the text.</dd>
  <dt class="name">av:occurrence</dt>
  <dd class="meaning">A <a href="#occurrence">occurrence</a> of the text, by its eId. A template with one variable, <span class="mono">eId</span>.
    For example, <span class="mono">art_3</span> or <span class="mono">anx/pnt_1.2</span>.</dd>
  <dt class="name">av:preparation</dt>
  <dd class="meaning">The <a href="#preparation">preparation</a> of the texts of the act in the language.</dd>
  <dt class="name">describedby</dt>
  <dd class="meaning">The JSON Schema of the answer.</dd>
</dl>
<h4 class="aspect">Blocks</h4>
<p>The <span class="mono">type</span> of a block tells what it is:</p>
<dl class="api-members">
  <dt class="name">text</dt>
  <dd class="meaning">A paragraph of running text.</dd>
  <dt class="name">occurrence</dt>
  <dd class="meaning">An article, a paragraph, a point, an annex and so on. It has an <span class="mono">eId</span>, a
    <span class="mono">kind</span>, and its blocks in <span class="mono">content</span>. It can have a
    <span class="mono">num</span>, a <span class="mono">heading</span> and a <span class="mono">subheading</span>. The
    list of values of <span class="mono">kind</span> can become longer.</dd>
  <dt class="name">table</dt>
  <dd class="meaning">A table, in <span class="mono">rows</span> of <span class="mono">cells</span>. A cell holds blocks, because a cell
    can hold occurrences.</dd>
  <dt class="name">figure</dt>
  <dd class="meaning">An image, by the name of its file.</dd>
  <dt class="name">quotation</dt>
  <dd class="meaning">Text that an amending act quotes. It is not law of the act that quotes it.</dd>
  <dt class="name">keptDeletion</dt>
  <dd class="meaning">A kept deletion: blocks that an act deleted, which the consolidated version continues to show with the tag of that act.
    They are not in force.</dd>
</dl>
<p>A block that a consolidation changed has <span class="mono">tags</span>: for each tag, the amending act, by its CELEX
  number, and what it did.</p>
<h4 class="aspect">Running text</h4>
<p>Running text has two forms. <span class="mono">text</span> is plain text. It does not have the markers of footnotes or
  the words that an amendment deleted. <span class="mono">html</span> is HTML with only these elements:</p>
<ul class="values">
  <li><span class="mono">b</span>, <span class="mono">i</span>, <span class="mono">u</span>, <span class="mono">s</span>,
    <span class="mono">sup</span>, <span class="mono">sub</span>, and <span class="mono">span</span> with a
    <span class="mono">class</span>, for typefaces.</li>
  <li><span class="mono">time</span>, with <span class="mono">datetime</span>, for a date.</li>
  <li><span class="mono">cite</span> for a reference to the Official Journal, and <span class="mono">a</span> for a
    link. The marker of a footnote links to <span class="mono">#</span> and the footnote's <span class="mono">eId</span>.</li>
  <li><span class="mono">span</span> with <span class="mono">data-act</span> and <span class="mono">data-modification</span>
    for words that an amending act changed, and <span class="mono">s</span> with them for words that it deleted.</li>
  <li><span class="mono">ins</span> and <span class="mono">del</span> for the words of the edits of a comparison.</li>
  <li><span class="mono">br</span>, <span class="mono">span</span> with <span class="mono">lang</span>,
    <span class="mono">img</span>, and <span class="mono">math</span> in MathML.</li>
</ul>
