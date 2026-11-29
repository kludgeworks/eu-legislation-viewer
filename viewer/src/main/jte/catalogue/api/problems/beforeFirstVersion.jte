@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The problem type before-first-version in the documentation of the API. --%>
<p>The day asked is before the first day on which the text of the act applies. On that day, there is no law of the
  act. The status is <span class="mono">404 Not Found</span>.</p>
@template.layout.apiExample(example = examples.of("act/before-first-version"))
<dl class="api-members">
  <dt class="name">day</dt>
  <dd class="meaning">The day asked.</dd>
  <dt class="name">dateOfDocument</dt>
  <dd class="meaning">The day on which the act was adopted or signed. It is there only if the Publications Office gives it.</dd>
  <dt class="name">firstApplies</dt>
  <dd class="meaning">The first day on which the text applies.</dd>
  <dt class="name">firstVersion</dt>
  <dd class="meaning">The address of the first version.</dd>
</dl>
