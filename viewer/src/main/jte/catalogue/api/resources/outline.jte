@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Outline" in the documentation of the API: its members, its links and its examples. --%>
<p>The outline of a text: the occurrences that have a title, in order. These are the articles, the annexes, the divisions,
  and the levels of an annex that have a heading. It links to the text, <span class="mono">up</span>, and to an occurrence by
  its eId, <a class="mono" href="#occurrence">av:occurrence</a>.</p>
<h4>Members</h4>
<dl class="api-members">
  <dt>entries</dt>
  <dd>
    <p>The outermost occurrences. Each has:</p>
    <dl class="api-members">
      <dt>eId</dt>
      <dd>Its eId. For example, <span class="mono">art_3</span>.</dd>
      <dt>kind</dt>
      <dd>What it is. For example, <span class="mono">article</span>.</dd>
      <dt>num</dt>
      <dd>Its number as printed. For example, <span class="mono">Article 3</span>. Empty if it has none.</dd>
      <dt>heading</dt>
      <dd>Its heading. Empty if it has none.</dd>
      <dt>entries</dt>
      <dd>The occurrences below it.</dd>
    </dl>
  </dd>
</dl>
