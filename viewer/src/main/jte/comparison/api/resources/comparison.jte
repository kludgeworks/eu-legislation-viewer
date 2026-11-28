@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Comparison" in the documentation of the API: its members, its links and its examples. --%>
<p>The comparison of the text of an act in one language between two versions. It lists each provision that changed.
  To get it, fill in the template <a class="mono" href="#comparisons">av:comparisons</a> of the act with two days:</p>
@template.layout.apiExample(example = examples.of("comparisons/lookup"))
<p>The answer redirects to the comparison of the two texts that show the law on the two days. That is the text of
  the version that applies on the day. If an amending act applies on the day and that version does not include it,
  it is the text of the first version that includes the act. The address keeps a day that is not the first day of
  its version, as <span class="mono">fromDay</span> or <span class="mono">toDay</span>.</p>
<p>If a text is not ready, the answer is <span class="mono">202 Accepted</span>. See <a href="#waiting">Waiting</a>.</p>
<h4>Members</h4>
<dl class="api-members">
  <dt>from</dt>
  <dd>The first day of the earlier version.</dd>
  <dt>to</dt>
  <dd>The first day of the later version.</dd>
  <dt>fromDay, toDay</dt>
  <dd>The two days of the law that the comparison is of. Without a day in the address, it is the first day of the
    version.</dd>
  <dt>language</dt>
  <dd>The language, by the EU's code. For example, <span class="mono">eng</span>.</dd>
  <dt>amendingAct</dt>
  <dd>The act whose changes the comparison is limited to. Null if it is not limited.</dd>
  <dt>withoutPreamble</dt>
  <dd><span class="mono">earlier</span> or <span class="mono">later</span>: the text that has no preamble while the
    other has one. The comparison then does not compare the preambles. Null if both or neither have one.</dd>
  <dt>amendingActs</dt>
  <dd>The amending acts between the two texts, in the order that the texts include them. Corrigenda are not in
    the list, and acts that change only the text in other languages are not. Each has
    <span class="mono">act</span>, its CELEX number, <span class="mono">cited</span>, for example
    <span class="mono">2019/103</span>, and <span class="mono">journal</span>, its reference in the Official
    Journal, or null.</dd>
  <dt>madeBy</dt>
  <dd>The CELEX number of the one act that made every difference. Null if a difference has no known act, or if
    two or more acts made the differences.</dd>
</dl>
<p>The differences are in <span class="mono">_embedded.item</span>, in the order of the text. Each has the members of a
  <a href="#difference">difference</a> except <span class="mono">before</span>, <span class="mono">after</span>,
  <span class="mono">changes</span> and <span class="mono">shown</span>, and a link to the difference,
  <span class="mono">self</span>.</p>
<h4>Links</h4>
<dl class="api-members">
  <dt>up</dt>
  <dd>The act.</dd>
  <dt>av:difference</dt>
  <dd>A <a href="#difference">difference</a>, by the eId of its occurrence. A template with one variable,
    <span class="mono">eId</span>.</dd>
</dl>
@template.layout.apiExample(example = examples.of("comparisons/comparison"))
