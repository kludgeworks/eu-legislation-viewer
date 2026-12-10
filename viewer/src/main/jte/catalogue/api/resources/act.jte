@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Act" in the documentation of the API: its members, its links and its examples. --%>
<p>An EU act, by its CELEX number.</p>
<h4 class="aspect">Members</h4>
<dl class="api-members">
  <dt class="name">celex</dt>
  <dd class="meaning">Its CELEX number.</dd>
  <dt class="name">eli</dt>
  <dd class="meaning">The path of its ELI. For example, <span class="mono">reg_impl/2015/1998</span>. Older acts have none.</dd>
  <dt class="name">type</dt>
  <dd class="meaning">Its resource type, as the code of the Publications Office. For example, <span class="mono">REG_IMPL</span>.</dd>
  <dt class="name">titles</dt>
  <dd class="meaning">Its title in each language that the Publications Office has, by the EU's code of the language. For example,
    <span class="mono">eng</span>.</dd>
  <dt class="name">dateOfDocument</dt>
  <dd class="meaning">The day on which it was adopted or signed.</dd>
  <dt class="name">inForce</dt>
  <dd class="meaning"><span class="mono">true</span> if it is in force, as the Publications Office records it.</dd>
  <dt class="name">endOfValidity</dt>
  <dd class="meaning">The day on which it stops to apply. Null if it has no end.</dd>
</dl>
<h4 class="aspect">Links</h4>
<dl class="api-members">
  <dt class="name">version-history</dt>
  <dd class="meaning">The list of its <a href="#version">versions</a>.</dd>
  <dt class="name">latest-version</dt>
  <dd class="meaning">Its latest version.</dd>
  <dt class="name">av:on</dt>
  <dd class="meaning"><a href="#on">The law on a day</a>. A template with one variable, <span class="mono">day</span>. For example,
    <span class="mono">2022-02-14</span>.</dd>
  <dt class="name">av:history</dt>
  <dd class="meaning">Its <a href="#history">history</a>, by its changes to the text in one language. A template with one variable,
    <span class="mono">language</span>. For example, <span class="mono">eng</span>.</dd>
  <dt class="name">av:amendments</dt>
  <dd class="meaning">The <a href="#amendments">amendments</a> of its provisions.</dd>
  <dt class="name" id="comparisons">av:comparisons</dt>
  <dd class="meaning">
    <p>Finds the <a href="#comparison">comparison</a> of its text in one language between the law on two days. The
      answer redirects to the comparison of the versions that apply on the two days. A template with these query
      parameters:</p>
    <dl class="api-members">
      <dt class="name">from</dt>
      <dd class="meaning">The first day.</dd>
      <dt class="name">to</dt>
      <dd class="meaning">The second day. It must not be before <span class="mono">from</span>.</dd>
      <dt class="name">language</dt>
      <dd class="meaning">The language. For example, <span class="mono">eng</span>.</dd>
      <dt class="name">amendingAct</dt>
      <dd class="meaning">Optional. The CELEX number of an act. The comparison then gives the changes between the first text
        that includes that act and the text immediately before it. That text must be after <span class="mono">from</span>
        and not after <span class="mono">to</span>. If it is not, the status is <span class="mono">404 Not Found</span>.</dd>
    </dl>
    <p>If <span class="mono">from</span>, <span class="mono">to</span> or <span class="mono">language</span> is missing,
      or <span class="mono">from</span> is after <span class="mono">to</span>, the status is
      <span class="mono">400 Bad Request</span>.</p>
  </dd>
</dl>
@template.site.apiExample(example = examples.of("act/act"))
