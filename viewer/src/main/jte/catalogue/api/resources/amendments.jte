@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "Amendments" in the documentation of the API: its members, its links and its examples. --%>
<p>The changes that other acts made to the provisions of an act, as the Publications Office records them. It links to
  the act, <span class="mono">up</span>.</p>
<h4 class="aspect">Members</h4>
<dl class="api-members">
  <dt class="name">amendments</dt>
  <dd class="meaning">
    <p>Each change. It has:</p>
    <dl class="api-members">
      <dt class="name">act</dt>
      <dd class="meaning">The CELEX number of the amending act.</dd>
      <dt class="name">cited</dt>
      <dd class="meaning">How the Official Journal cites the amending act. For example, <span class="mono">2019/103</span>.</dd>
      <dt class="name">location</dt>
      <dd class="meaning">Where it acts, as the Publications Office codes it. For example,
        <span class="mono">AN PO 8.1.2.3 PTA (c)</span>.</dd>
      <dt class="name">role</dt>
      <dd class="meaning">What it did: <span class="mono">replacement</span>, <span class="mono">addition</span>,
        <span class="mono">deletion</span>, <span class="mono">repeal</span>, <span class="mono">amendment</span>,
        <span class="mono">extension</span>, <span class="mono">suspension</span>, <span class="mono">deferral</span>
        or <span class="mono">other</span>.</dd>
      <dt class="name">from</dt>
      <dd class="meaning">The day from which it applies. Null if the Publications Office has none.</dd>
      <dt class="name">until</dt>
      <dd class="meaning">The day on which it ends, for a change that lapses. Null for the others.</dd>
      <dt class="name">languages</dt>
      <dd class="meaning">For an act that corrects only some languages: those languages. Empty if it changes all of them.</dd>
    </dl>
  </dd>
  <dt class="name">dates</dt>
  <dd class="meaning">
    <p>The dates of each amending act, by its CELEX number. Each date has:</p>
    <dl class="api-members">
      <dt class="name">date</dt>
      <dd class="meaning">The day. Null if the Publications Office has a placeholder or a date that cannot be.</dd>
      <dt class="name">kind</dt>
      <dd class="meaning"><span class="mono">entry_into_force</span>, <span class="mono">application</span>,
        <span class="mono">taking_effect</span> or <span class="mono">transposition</span>: the day from which the
        Member States apply a directive.</dd>
      <dt class="name">forPart</dt>
      <dd class="meaning"><span class="mono">true</span> if it is for a part of the act only.</dd>
      <dt class="name">provisional</dt>
      <dd class="meaning"><span class="mono">true</span> if the act applies provisionally from it, before it enters into force. For
        example, an international agreement that applies from a day that a notice in the Official Journal
        gives.</dd>
      <dt class="name">clause</dt>
      <dd class="meaning">What sets it, as the Publications Office writes it. For example, <span class="mono">DATPUB +20 V ART 2</span>.</dd>
      <dt class="name">source</dt>
      <dd class="meaning">Which source settled the day: <span class="mono">cellar</span>,
        <span class="mono">clause_and_journal</span>, <span class="mono">text</span> or
        <span class="mono">not_confirmed</span>.</dd>
      <dt class="name">provisions</dt>
      <dd class="meaning">The provisions that set it. Each has its <span class="mono">type</span>
        (<span class="mono">article</span> or <span class="mono">annex</span>), its
        <span class="mono">number</span>, and how the act cites it, <span class="mono">cited</span>.</dd>
      <dt class="name">from, days</dt>
      <dd class="meaning">What the clause counts the days from, for example <span class="mono">publication</span>, and how many
        days. Null if the clause counts no days.</dd>
      <dt class="name">amendedBy, setBy</dt>
      <dd class="meaning">The CELEX numbers of the acts that amended the date, and of the acts that set it.</dd>
    </dl>
  </dd>
</dl>
