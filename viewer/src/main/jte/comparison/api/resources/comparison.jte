@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Comparison" in the documentation of the API: its members, its links and its examples. --%>
<p>The comparison of the text of an act in one language between two versions. It lists each provision that changed.
  To get it, fill in the template <a class="mono" href="#comparisons">av:comparisons</a> of the act with two days:</p>
@template.site.apiExample(example = examples.of("comparisons/lookup"))
<p>The answer redirects to the comparison of the two texts that show the law on the two days. That is the text of
  the version that applies on the day. If an amending act applies on the day and that version does not include it,
  it is the text of the first version that includes the act. The address keeps a day that is not the first day of
  its version, as <span class="mono">fromDay</span> or <span class="mono">toDay</span>.</p>
<p>If a text is not ready, the answer is <span class="mono">202 Accepted</span>. See <a href="#waiting">Waiting</a>.</p>
<h4 class="aspect">Members</h4>
<dl class="api-members">
  <dt class="name">from</dt>
  <dd class="meaning">The first day of the earlier version.</dd>
  <dt class="name">to</dt>
  <dd class="meaning">The first day of the later version.</dd>
  <dt class="name">fromDay, toDay</dt>
  <dd class="meaning">The two days of the law that the comparison is of. Without a day in the address, it is the first day of the
    version.</dd>
  <dt class="name">language</dt>
  <dd class="meaning">The language, by the EU's code. For example, <span class="mono">eng</span>.</dd>
  <dt class="name">amendingAct</dt>
  <dd class="meaning">The act to which the comparison is limited. The differences are then those between the first text that
    includes the act and the text immediately before it. That text is after <span class="mono">from</span> and not after
    <span class="mono">to</span>. Null if it is not limited.</dd>
  <dt class="name">withoutPreamble</dt>
  <dd class="meaning"><span class="mono">earlier</span> or <span class="mono">later</span>: the text that has no preamble while the
    other has one. The comparison then does not compare the preambles. Null if the two have one or none has one.</dd>
  <dt class="name">amendingActs</dt>
  <dd class="meaning">The amending acts between the two texts, in the order that the texts include them. Corrigenda are not in
    the list, and acts that change only the text in other languages are not. Each has
    <span class="mono">act</span>, its CELEX number, <span class="mono">cited</span>, for example
    <span class="mono">2019/103</span>, and <span class="mono">journal</span>, its reference in the Official
    Journal, or null.</dd>
  <dt class="name">madeBy</dt>
  <dd class="meaning">The CELEX number of the one act that made each difference. Null if a difference has no known act, or if
    two or more acts made the differences.</dd>
</dl>
<p>The differences are in <span class="mono">_embedded.item</span>, in the order of the text. Each has the members of a
  <a href="#difference">difference</a> but not <span class="mono">before</span>, <span class="mono">after</span>,
  <span class="mono">changes</span> and <span class="mono">shown</span>, and a link to the difference,
  <span class="mono">self</span>.</p>
<h4 class="aspect">Links</h4>
<dl class="api-members">
  <dt class="name">up</dt>
  <dd class="meaning">The act.</dd>
  <dt class="name">av:difference</dt>
  <dd class="meaning">A <a href="#difference">difference</a>, by its path. A template with one variable,
    <span class="mono">difference</span>: the eId of the occurrence, for example <span class="mono">anx/pnt_6.1.3</span>.
    For a deleted occurrence, <span class="mono">deleted/</span> comes before the eId, for example
    <span class="mono">deleted/anx/pnt_6.1.3</span>. The later text can keep a deleted occurrence and have a live occurrence
    with the same eId: these are two differences.</dd>
</dl>
@template.site.apiExample(example = examples.of("comparisons/comparison"))
