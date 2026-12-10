@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Version" in the documentation of the API: its members, its links and its examples. --%>
<p>A version of an act: its original text, or a consolidated version. A version applies from its date until the date
  of the next version.</p>
<h4 class="aspect">Members</h4>
<dl class="api-members">
  <dt class="name">version</dt>
  <dd class="meaning">Where it is in the versions: <span class="mono">oj</span> for the original text, or the day from which it
    applies.</dd>
  <dt class="name">kind</dt>
  <dd class="meaning"><span class="mono">original</span> or <span class="mono">consolidated</span>.</dd>
  <dt class="name">date</dt>
  <dd class="meaning">The day from which it applies.</dd>
  <dt class="name">celex</dt>
  <dd class="meaning">The CELEX number of the document that holds its text.</dd>
  <dt class="name">interim</dt>
  <dd class="meaning"><span class="mono">true</span> if the Publications Office can revise it at this time.</dd>
  <dt class="name">integrates</dt>
  <dd class="meaning">The CELEX numbers of the acts that the Publications Office consolidated in this version.</dd>
  <dt class="name">languages</dt>
  <dd class="meaning">The languages in which the viewer can show its text, by the EU's codes.</dd>
</dl>
<h4 class="aspect">Links</h4>
<dl class="api-members">
  <dt class="name">up</dt>
  <dd class="meaning">The act.</dd>
  <dt class="name">version-history</dt>
  <dd class="meaning">The list of the versions of the act.</dd>
  <dt class="name">predecessor-version</dt>
  <dd class="meaning">The version before it. Not in the answer for the first version.</dd>
  <dt class="name">successor-version</dt>
  <dd class="meaning">The version after it. Not in the answer for the latest version.</dd>
  <dt class="name">av:text</dt>
  <dd class="meaning">Its <a href="#text">text</a>, one link for each language. The <span class="mono">hreflang</span> of the link
    gives the language.</dd>
</dl>
<p>The list of versions, <span class="mono">version-history</span>, has each version in
  <span class="mono">_embedded.item</span>, the first one first. It links to the act, <span class="mono">up</span>, to
  the first version, <span class="mono">first</span>, and to the latest version,
  <span class="mono">latest-version</span>.</p>
