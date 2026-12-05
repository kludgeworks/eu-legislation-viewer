@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Outline" in the documentation of the API: its members, its links and its examples. --%>
<p>The outline of a text: the occurrences that have a title, in order. These are the articles, the annexes, the divisions,
  and the levels of an annex that have a heading. It does not list an occurrence that an act deleted and that the text keeps
  as a kept deletion. It does not list a level in a cell of a table. It links to the text, <span class="mono">up</span>, and to an occurrence by
  its eId, <a class="mono" href="#occurrence">av:occurrence</a>.</p>
<h4 class="aspect">Members</h4>
<dl class="api-members">
  <dt class="name">entries</dt>
  <dd class="meaning">
    <p>The outermost occurrences. Each has:</p>
    <dl class="api-members">
      <dt class="name">eId</dt>
      <dd class="meaning">Its eId. For example, <span class="mono">art_3</span>.</dd>
      <dt class="name">kind</dt>
      <dd class="meaning">What it is. For example, <span class="mono">article</span>.</dd>
      <dt class="name">num</dt>
      <dd class="meaning">Its number as printed. For example, <span class="mono">Article 3</span>. Empty if it has none.</dd>
      <dt class="name">heading</dt>
      <dd class="meaning">Its heading. Empty if it has none.</dd>
      <dt class="name">entries</dt>
      <dd class="meaning">The occurrences below it.</dd>
    </dl>
  </dd>
</dl>
