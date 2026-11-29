@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Root" in the documentation of the API: its members, its links and its examples. --%>
<p>The start of the API, <span class="mono">/api</span>. It has only links.</p>
<h4 class="aspect">Links</h4>
<dl class="api-members">
  <dt class="name">av:act</dt>
  <dd class="meaning">An <a href="#act">act</a>, by its CELEX number. A template with one variable, <span class="mono">celex</span>. For example,
    <span class="mono">32015R1998</span> or <span class="mono">12016E/TXT</span>.</dd>
  <dt class="name" id="act-by-celex">av:act-by-celex</dt>
  <dd class="meaning">Finds an act by a CELEX number, in the query parameter <span class="mono">celex</span>. The answer redirects to the
    act. The CELEX number of a consolidated version redirects to that version. For example,
    <span class="mono">02015R1998-20260322</span>.</dd>
  <dt class="name" id="act-by-eli">av:act-by-eli</dt>
  <dd class="meaning">Finds an act by its ELI, in the query parameter <span class="mono">eli</span>. For example,
    <span class="mono">reg_impl/2015/1998</span>. The answer redirects to the act.</dd>
  <dt class="name">av:search</dt>
  <dd class="meaning">Finds acts by the words of their title: a <a href="#search">search</a>. A template with the query parameters
    <span class="mono">q</span>, <span class="mono">type</span> and <span class="mono">page</span>.</dd>
  <dt class="name">service-doc</dt>
  <dd class="meaning">This page.</dd>
</dl>
<p>For example, find an act by its CELEX number:</p>
@template.layout.apiExample(example = examples.of("act/lookup"))
