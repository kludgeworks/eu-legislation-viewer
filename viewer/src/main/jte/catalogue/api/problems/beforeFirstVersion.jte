@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The problem type before-first-version in the documentation of the API. --%>
<p>The day asked is before the first day on which the text of the act applies. On that day, there is no law of the
  act. The status is <span class="mono">404 Not Found</span>.</p>
@template.layout.apiExample(example = examples.of("act/before-first-version"))
<dl class="api-members">
  <dt>day</dt>
  <dd>The day asked.</dd>
  <dt>dateOfDocument</dt>
  <dd>The day on which the act was adopted or signed. It is there only if the Publications Office gives it.</dd>
  <dt>firstApplies</dt>
  <dd>The first day on which the text applies.</dd>
  <dt>firstVersion</dt>
  <dd>The address of the first version.</dd>
</dl>
