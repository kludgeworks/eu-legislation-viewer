@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Occurrence" in the documentation of the API: its members, its links and its examples. --%>
<p>An occurrence of a text, by its eId, with all its content and the footnotes that it refers to. Its JSON Schema is
  <a class="mono" href="/api/schemas/v1/occurrence.schema.json">occurrence.schema.json</a>. If the text has no such occurrence, the
  status is <span class="mono">404 Not Found</span>.</p>
<h4 class="aspect">Members</h4>
<dl class="api-members">
  <dt class="name">occurrence</dt>
  <dd class="meaning">The occurrence, as a block of the <a href="#text">text</a>.</dd>
  <dt class="name">footnotes</dt>
  <dd class="meaning">The footnotes that the occurrence refers to, in the order of the text. Not in the answer if there are none.</dd>
</dl>
<h4 class="aspect">Links</h4>
<dl class="api-members">
  <dt class="name">up</dt>
  <dd class="meaning">The text.</dd>
  <dt class="name">describedby</dt>
  <dd class="meaning">The JSON Schema of the answer.</dd>
</dl>
@template.site.apiExample(example = examples.of("act/occurrence"))
