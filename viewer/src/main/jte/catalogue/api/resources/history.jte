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
<h4>Links</h4>
<dl class="api-members">
  <dt>av:amending</dt>
  <dd>One amending act in the history on the day, with each of its changes. A template with one variable,
    <span class="mono">amending</span>: the CELEX number of the amending act. For example,
    <span class="mono">32019R0103</span>. The history of two days does not have this link.</dd>
</dl>
@template.layout.apiExample(example = examples.of("act/history-on"))
<h4>The history of two days</h4>
<p>The same members as the history on a day, for two days in their order. The <span class="mono">state</span> is
  null. The amending acts are as they stand on the second day.</p>
@template.layout.apiExample(example = examples.of("act/history-between"))
<h4>One amending act in the history on a day</h4>
<p>How one amending act stands on the day, and each of its changes to the text in the language with its state. It
  links to the history on the day, <span class="mono">up</span>. It gives each fact that the page of the amending
  act shows. An act that does not amend the act in the language answers 404.</p>
<dl class="api-members">
  <dt>day</dt>
  <dd>The day asked.</dd>
  <dt>act</dt>
  <dd>How the amending act is cited and where it was published, with the members of <span class="mono">act</span>
    above.</dd>
  <dt>amends</dt>
  <dd>The act that it amends, with the same members.</dd>
  <dt>state, applies, notApplying, notKnown, applying</dt>
  <dd>As the members of an amending act in the history on a day.</dd>
  <dt>inTheOrderOfTheText</dt>
  <dd>Whether the changes are in the order of the text. They are in the order of the data while no text of the act
    is prepared.</dd>
  <dt>wording</dt>
  <dd>The two texts that show the wording of the changes: <span class="mono">from</span>, the date of the version
    before the first version with the amending act, and <span class="mono">to</span>, the date of that first
    version. The comparison of the two days shows each change. Null if no version has the amending act, or if one
    of the two texts is not prepared.</dd>
  <dt>changes</dt>
  <dd>
    <p>Each change of the amending act to the text in the language. Each has:</p>
    <dl class="api-members">
      <dt>place</dt>
      <dd>Where, in words. For example, <span class="mono">Article 3, point 8</span>. Empty where the data has no
        name.</dd>
      <dt>location</dt>
      <dd>Where, as Cellar codes it.</dd>
      <dt>role</dt>
      <dd>What the act did: <span class="mono">replacement</span>, <span class="mono">addition</span>,
        <span class="mono">deletion</span>, <span class="mono">repeal</span>, <span class="mono">amendment</span>,
        <span class="mono">extension</span>, <span class="mono">suspension</span>,
        <span class="mono">deferral</span> or <span class="mono">other</span>.</dd>
      <dt>from, until, languages</dt>
      <dd>As the members of an amendment: the days as Cellar has them, and the only languages that it changes.</dd>
      <dt>appliesFrom</dt>
      <dd>The day from which the change applies, as the dates of the amending act tell. Null if the data does not
        give one day.</dd>
      <dt>state</dt>
      <dd>The state of the change on the day, with the members of <span class="mono">state</span> above.</dd>
      <dt>occurrences</dt>
      <dd>The eIds of the occurrences of the two texts that are the change. Empty if the two texts are not
        prepared.</dd>
    </dl>
  </dd>
  <dt>parts</dt>
  <dd>The changes by the day from which they apply, in the order of the days. Each has
    <span class="mono">from</span>, the day, <span class="mono">changes</span>, how many changes apply from it, and
    <span class="mono">state</span>, the state on the day of a change that applies from it. The changes with no
    such day are last, with a null <span class="mono">from</span> and a null <span class="mono">state</span>.</dd>
  <dt>otherActs</dt>
  <dd>The CELEX numbers of the other acts that the first version with the amending act has.</dd>
  <dt>corrigenda</dt>
  <dd>The corrigenda of the amending act, as the corrigenda of the act above.</dd>
</dl>
@template.layout.apiExample(example = examples.of("act/history-amending"))
