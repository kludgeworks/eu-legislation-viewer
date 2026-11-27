@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "The law on a day" in the documentation of the API: its members, its links and its examples. --%>
<p>The versions of an act that apply on a day. Usually one version applies. On a day on which an original text and a
  consolidated version apply in different languages, both apply.</p>
<p>If the day is before the first version, the answer is the problem
  <a class="mono" href="#before-first-version">before-first-version</a>.</p>
<h4>Members</h4>
<dl class="api-members">
  <dt>day</dt>
  <dd>The day asked.</dd>
  <dt>until</dt>
  <dd>The day on which the next version starts. Null if no version starts later.</dd>
  <dt>deferredApplication</dt>
  <dd>
    <p>The deferred application of the act itself: the act is in force, but it does not apply in full on the day
      yet. For example, 2016/679 on 1 March 2017. Null if the act applies in full on the day. It has:</p>
    <dl class="api-members">
      <dt>inFull</dt>
      <dd>The date from which the act applies in full, as in the dates of <span class="mono">amendments</span>:
        <span class="mono">date</span>, <span class="mono">kind</span>, <span class="mono">forPart</span> and
        <span class="mono">clause</span>.</dd>
      <dt>partial</dt>
      <dd>Whether a part of the act applies on the day already. For example, 2018/1862 on 1 August 2022.</dd>
      <dt>languages</dt>
      <dd>The languages in which a version gives the text on the day.</dd>
    </dl>
  </dd>
  <dt>divergences</dt>
  <dd>
    <p>Where the text of the versions is not the law on the day, because of a pending or a prospective amendment. The
      act itself is not among them: see <span class="mono">deferredApplication</span>. Each has:</p>
    <dl class="api-members">
      <dt>kind</dt>
      <dd><span class="mono">pending</span>: a pending amendment. The act applies, but the text does not include it.
        <span class="mono">prospective</span>: a prospective amendment. The text includes it, but the act does not apply
        yet.
        <span class="mono">undated</span>: an undated pending amendment. The act is in force and the text does not include
        it, but Cellar does not give the day from which it applies.</dd>
      <dt>act</dt>
      <dd>The CELEX number of the act.</dd>
      <dt>cited</dt>
      <dd>How the Official Journal cites it. For example, <span class="mono">2017/815</span>.</dd>
      <dt>appliesFrom</dt>
      <dd>The day from which the provisions in <span class="mono">places</span> apply. If
        <span class="mono">places</span> is empty, the day from which the whole amending act applies. Null for an
        <span class="mono">undated</span> one.</dd>
      <dt>clause</dt>
      <dd>What sets the day from which the act applies, as the Publications Office writes it. For example,
        <span class="mono">MA V ART 2</span>.</dd>
      <dt>includedIn</dt>
      <dd>The first version that includes its text: <span class="mono">oj</span>, or its date. Null for a pending
        amendment that no version includes yet, and for an <span class="mono">undated</span> one.</dd>
      <dt>places</dt>
      <dd>The provisions that the act changes and that are pending or prospective, in the order of the text. Each has a
        <span class="mono">location</span>, as Cellar gives it, and a <span class="mono">name</span>, for example
        <span class="mono">point 4.1.3.3</span>. Empty if the texts do not tell which provisions; then the act is
        compared as a whole.</dd>
      <dt>languages</dt>
      <dd>The languages whose text differs. An amending act can change the text of some languages only.</dd>
    </dl>
  </dd>
</dl>
<p>The versions that apply are in <span class="mono">_embedded</span>, as <a class="mono" href="#version">av:version</a>.
  The answer links to the act, <span class="mono">up</span>.</p>
<p>The relation <span class="mono">av:on</span> gives a resource on a day. On an act, that is the law on a day. On the
  <a href="#history">history</a> of an act, it is the history on a day.</p>
@template.layout.apiExample(example = examples.of("act/on"))
