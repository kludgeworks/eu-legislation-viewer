@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "History" in the documentation of the API: its members, its links and its examples. --%>
<p>The history of an act, by its changes to the text in one language: the state of the act itself for each day, and the
  state of each act that amends it. An amending act can change the text of some languages only, so the history is of
  one language. It links to the act, <span class="mono">up</span>.</p>
<h4>Members</h4>
<dl class="api-members">
  <dt>state</dt>
  <dd>
    <p>The states of the act itself, as periods in order. Each has:</p>
    <dl class="api-members">
      <dt>from</dt>
      <dd>The first day of the period. Null if it has no start.</dd>
      <dt>until</dt>
      <dd>The first day of the next period. Null if it has no end.</dd>
      <dt>value</dt>
      <dd>The state of the act in the period, as in the history on a day.</dd>
    </dl>
  </dd>
  <dt>amendingActs</dt>
  <dd>
    <p>Each amending act, newest first. Each has:</p>
    <dl class="api-members">
      <dt>celex</dt>
      <dd>Its CELEX number.</dd>
      <dt>state</dt>
      <dd>Its state as a whole, as periods in order. The <span class="mono">value</span> of a period is the code of
        the state.</dd>
    </dl>
  </dd>
</dl>
<h4>Links</h4>
<dl class="api-members">
  <dt>av:on</dt>
  <dd>The history on a day. A template with one variable, <span class="mono">day</span>. For example,
    <span class="mono">2022-02-14</span>.</dd>
  <dt>av:between</dt>
  <dd>The history of two days. A template with two variables, <span class="mono">from</span> and
    <span class="mono">to</span>.</dd>
</dl>
@template.layout.apiExample(example = examples.of("act/history"))
<h4>The history on a day</h4>
<p>The same history, read for one day. It links to the history, <span class="mono">up</span>. It gives each fact that
  the History page of the act shows.</p>
<dl class="api-members">
  <dt>day</dt>
  <dd>The day asked. With two days, the second day.</dd>
  <dt>first</dt>
  <dd>The first of two days. Null for one day.</dd>
  <dt>act</dt>
  <dd>
    <p>How the act is cited and where it was published. It has:</p>
    <dl class="api-members">
      <dt>celex</dt>
      <dd>Its CELEX number.</dd>
      <dt>cited</dt>
      <dd>How it is cited. For example, <span class="mono">2022/1190</span>.</dd>
      <dt>title, titleLanguage</dt>
      <dd>Its title and the code of the language of the title. The title is in the language of the history if the
        catalogue has it in that language. If not, it is in English. Null if the catalogue has no title.</dd>
      <dt>journal</dt>
      <dd>Its place in the Official Journal: <span class="mono">series</span>, <span class="mono">number</span> or
        <span class="mono">issue</span>, the day <span class="mono">published</span>, and the
        <span class="mono">reference</span> as the Journal cites it. Null if the catalogue does not give it.</dd>
      <dt>eurLex</dt>
      <dd>Its address on EUR-Lex.</dd>
    </dl>
  </dd>
  <dt>state</dt>
  <dd>
    <p>The state of the act itself on the day, with the facts that give it. A fact that does not belong to the state
      is null. It has:</p>
    <dl class="api-members">
      <dt>state</dt>
      <dd><span class="mono">not_in_force</span>: the act is not in force yet.
        <span class="mono">not_applying</span>: the act is in force, and it does not apply yet.
        <span class="mono">in_part</span>: the act applies in part.
        <span class="mono">applies</span>: the act applies.
        <span class="mono">no_longer_in_force</span>: the act is no longer in force.
        <span class="mono">not_known</span>: the data does not tell the state.</dd>
      <dt>entryIntoForce</dt>
      <dd>The entry into force, for an act that is not in force yet.</dd>
      <dt>appliesFrom</dt>
      <dd>The day from which the act applies, if it applies from one day.</dd>
      <dt>appliesInFullFrom</dt>
      <dd>The day from which the whole act applies, for an act that applies in part.</dd>
      <dt>endOfValidity</dt>
      <dd>The end of validity, for an act that is no longer in force.</dd>
      <dt>repealedBy</dt>
      <dd>The CELEX numbers of the acts that repealed it.</dd>
      <dt>notKnownBecause</dt>
      <dd>Why the data does not tell the state. For example, <span class="mono">a_clause_sets_the_day</span>.</dd>
    </dl>
  </dd>
  <dt>repealedBy</dt>
  <dd>The acts that repealed the act, each cited as <span class="mono">act</span> is.</dd>
  <dt>dates</dt>
  <dd>The dates of the act itself, as in the <a href="#amendments">amendments</a>.</dd>
  <dt>unknownDays</dt>
  <dd>The provisions that set a day from which the act applies, where the data does not give the day.</dd>
  <dt>amendingActs</dt>
  <dd>
    <p>Each amending act, newest first, as it stands on the day. Each has the members of <span class="mono">act</span>
      above, and:</p>
    <dl class="api-members">
      <dt>state</dt>
      <dd>Its state as a whole, as a code of the states above.</dd>
      <dt>applies</dt>
      <dd>How many of its changes apply.</dd>
      <dt>notApplying</dt>
      <dd>How many of its changes do not apply yet.</dd>
      <dt>notKnown</dt>
      <dd>How many of its changes have a state that the data does not tell.</dd>
      <dt>changes</dt>
      <dd>How many changes it makes to the text in the language.</dd>
      <dt>applying</dt>
      <dd>When it applies, as its dates tell. Null if the data has no dates of it. Its
        <span class="mono">kind</span> is <span class="mono">from</span> (it applies from one
        <span class="mono">day</span>), <span class="mono">from_more_than_one_day</span> (its parts apply from the
        <span class="mono">days</span>), <span class="mono">set_by</span> (a provision sets the day, and the data does
        not give it) or <span class="mono">in_force</span> (the data gives only the entry into force, as
        <span class="mono">day</span>). Its <span class="mono">dates</span> are as the dates of the act.</dd>
    </dl>
  </dd>
  <dt>between</dt>
  <dd>For two days: whether the act has a text on the first day, <span class="mono">textOnTheFirstDay</span>, and
    the CELEX numbers of the amending acts between the days, <span class="mono">amendingActs</span>. Null for one
    day.</dd>
  <dt>corrigenda</dt>
  <dd>The corrigenda of the act. Each has the members of <span class="mono">act</span> above, and
    <span class="mono">places</span>: the provisions that it corrects, in words.</dd>
</dl>
@template.layout.apiExample(example = examples.of("act/history-on"))
<h4>The history of two days</h4>
<p>The same members as the history on a day, for two days in their order. The <span class="mono">state</span> is
  null. The amending acts are as they stand on the second day.</p>
@template.layout.apiExample(example = examples.of("act/history-between"))
