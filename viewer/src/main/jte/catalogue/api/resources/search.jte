@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Search" in the documentation of the API: its members, its links and its examples. --%>
<p>One page of the acts that have given words in their title, the closest match first:
  <span class="mono">/api/acts?q=aviation+security</span>. The search reads the titles in English. It finds regulations,
  directives and decisions. It gives the same acts as the Find an act box of the viewer gives for the same words. The
  query parameters are:</p>
<dl class="api-members">
  <dt class="name">q</dt>
  <dd class="meaning">The words. The search uses the first ten, without their punctuation. If there are no words, the status is
    <span class="mono">400 Bad Request</span>.</dd>
  <dt class="name">type</dt>
  <dd class="meaning">The type of act: <span class="mono">all</span>, <span class="mono">regulation</span>, <span class="mono">directive</span>,
    <span class="mono">decision</span> or <span class="mono">amending</span>. Without it, the search is for all types.</dd>
  <dt class="name">page</dt>
  <dd class="meaning">The number of the page, from 1. Without it, the answer is the first page.</dd>
</dl>
<p>To open an act by its CELEX number or its ELI, use <a href="#act-by-celex">av:act-by-celex</a> or
  <a href="#act-by-eli">av:act-by-eli</a>.</p>
<h4 class="aspect">Members</h4>
<dl class="api-members">
  <dt class="name">words</dt>
  <dd class="meaning">The words that the search used, in lower case.</dd>
  <dt class="name">type</dt>
  <dd class="meaning">The type of act that the search is limited to.</dd>
  <dt class="name">page, size</dt>
  <dd class="meaning">The number of the page, and the most acts that a page has.</dd>
  <dt class="name">more</dt>
  <dd class="meaning">If there are more acts after this page.</dd>
  <dt class="name">acts</dt>
  <dd class="meaning">The acts. Each has its <span class="mono">celex</span>, the path of its <span class="mono">eli</span>, its resource
    <span class="mono">type</span>, its <span class="mono">title</span> in English, and <span class="mono">inForce</span>. Its
    <span class="mono">amends</span> lists the acts that it amends, each with its <span class="mono">celex</span> and its
    <span class="mono">eli</span>. The list is empty for an act that amends none. Follow <span class="mono">av:act</span> of the
    <a href="#root">root</a> with a <span class="mono">celex</span> to get an <a href="#act">act</a>.</dd>
</dl>
<h4 class="aspect">Links</h4>
<dl class="api-members">
  <dt class="name">next</dt>
  <dd class="meaning">The page after. Not in the answer on the last page.</dd>
  <dt class="name">prev</dt>
  <dd class="meaning">The page before. Not in the answer on the first page.</dd>
</dl>
@template.site.apiExample(example = examples.of("act/search"))
