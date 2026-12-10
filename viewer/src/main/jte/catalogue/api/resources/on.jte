@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "The law on a day" in the documentation of the API: its members, its links and its examples. --%>
<p>The versions of an act that apply on a day. Usually one version applies. On a day on which an original text and a
  consolidated version apply in different languages, the two apply.</p>
<p>If the day is before the first version, the answer is the problem
  <a class="mono" href="#before-first-version">before-first-version</a>.</p>
<h4 class="aspect">Members</h4>
<dl class="api-members">
  <dt class="name">day</dt>
  <dd class="meaning">The day asked.</dd>
  <dt class="name">until</dt>
  <dd class="meaning">The day on which the next version starts. Null if no version starts later.</dd>
  <dt class="name">deferredApplication</dt>
  <dd class="meaning">
    <p>The deferred application of the act itself: the act is in force, but it does not yet apply in full on the
      day. For example, 2016/679 on 1 March 2017. Null if the act applies in full on the day. It has:</p>
    <dl class="api-members">
      <dt class="name">inFull</dt>
      <dd class="meaning">The date from which the act applies in full, as in the dates of <span class="mono">amendments</span>:
        <span class="mono">date</span>, <span class="mono">kind</span>, <span class="mono">forPart</span>,
        <span class="mono">provisional</span> and <span class="mono">clause</span>.</dd>
      <dt class="name">partial</dt>
      <dd class="meaning"><span class="mono">true</span> if a part of the act applies on the day. For example, 2018/1862 on 1 August 2022.</dd>
      <dt class="name">languages</dt>
      <dd class="meaning">The languages in which a version gives the text on the day.</dd>
    </dl>
  </dd>
  <dt class="name">provisionalApplication</dt>
  <dd class="meaning">
    <p>The provisional application of the act itself: the act applies provisionally on the day, before it enters into
      force, and it is not yet in force. For example, the agreement 22026A00184 on 1 June 2026. Null if the act does not
      apply provisionally on the day. It has:</p>
    <dl class="api-members">
      <dt class="name">from</dt>
      <dd class="meaning">The date from which the act applies provisionally, as in the dates of
        <span class="mono">amendments</span>.</dd>
      <dt class="name">entryIntoForce</dt>
      <dd class="meaning">Its entry into force. Null if Cellar does not give it.</dd>
    </dl>
  </dd>
  <dt class="name">divergences</dt>
  <dd class="meaning">
    <p>Where the text of the versions is not the law on the day, because of a pending or a prospective amendment. The
      act itself is not one of them: see <span class="mono">deferredApplication</span>. Each has:</p>
    <dl class="api-members">
      <dt class="name">kind</dt>
      <dd class="meaning"><span class="mono">pending</span>: a pending amendment. The act applies, but the text does not include it.
        <span class="mono">prospective</span>: a prospective amendment. The text includes it, but the act does not apply yet.
        <span class="mono">undated</span>: an undated pending amendment. The act is in force and the text does not include
        it, but Cellar does not give the day from which it applies.</dd>
      <dt class="name">act</dt>
      <dd class="meaning">The CELEX number of the act.</dd>
      <dt class="name">cited</dt>
      <dd class="meaning">How the Official Journal cites it. For example, <span class="mono">2017/815</span>.</dd>
      <dt class="name">appliesFrom</dt>
      <dd class="meaning">The day from which the provisions in <span class="mono">places</span> apply. If
        <span class="mono">places</span> is empty, the day from which the whole amending act applies. Null for an
        <span class="mono">undated</span> one.</dd>
      <dt class="name">clause</dt>
      <dd class="meaning">What sets the day from which the act applies, as the Publications Office writes it. For example,
        <span class="mono">MA V ART 2</span>.</dd>
      <dt class="name">includedIn</dt>
      <dd class="meaning">The first version that includes its text: <span class="mono">oj</span>, or its date. Null for a pending
        amendment that no version includes, and for an <span class="mono">undated</span> one.</dd>
      <dt class="name">places</dt>
      <dd class="meaning">The provisions that the act changes and that are pending or prospective, in the order of the text. Each has a
        <span class="mono">location</span>, as Cellar gives it, and a <span class="mono">name</span>, for example
        <span class="mono">point 4.1.3.3</span>. Empty if the texts do not tell which provisions; then the act is
        compared as a whole.</dd>
      <dt class="name">languages</dt>
      <dd class="meaning">The languages in which the text is different. An amending act can change the text of some languages only.</dd>
    </dl>
  </dd>
</dl>
<p>The versions that apply are in <span class="mono">_embedded</span>, as <a class="mono" href="#version">av:version</a>.
  The answer links to the act, <span class="mono">up</span>.</p>
<p>The relation <span class="mono">av:on</span> gives a resource on a day. On an act, that is the law on a day. On the
  <a href="#history">history</a> of an act, it is the history on a day.</p>
@template.site.apiExample(example = examples.of("act/on"))
