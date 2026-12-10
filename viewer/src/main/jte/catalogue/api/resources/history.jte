@import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
@param ApiExamples examples
<%-- The resource "History" in the documentation of the API: its members, its links and its examples. --%>
<p>The history of an act, by its changes to the text in one language: the state of the act itself for each day, and the
  state of each act that amends it. An amending act can change the text of some languages only, so the history is of
  one language. It links to the act, <span class="mono">up</span>.</p>
<h4 class="aspect">Members</h4>
<dl class="api-members">
  <dt class="name">state</dt>
  <dd class="meaning">
    <p>The states of the act itself, as periods in order. Each has:</p>
    <dl class="api-members">
      <dt class="name">from</dt>
      <dd class="meaning">The first day of the period. Null if it has no start.</dd>
      <dt class="name">until</dt>
      <dd class="meaning">The first day of the next period. Null if it has no end.</dd>
      <dt class="name">value</dt>
      <dd class="meaning">The state of the act in the period, as in the history on a day.</dd>
    </dl>
  </dd>
  <dt class="name">amendingActs</dt>
  <dd class="meaning">
    <p>Each amending act, oldest first. Each has:</p>
    <dl class="api-members">
      <dt class="name">celex</dt>
      <dd class="meaning">Its CELEX number.</dd>
      <dt class="name">state</dt>
      <dd class="meaning">Its state as a whole, as periods in order. The <span class="mono">value</span> of a period is the code of
        the state.</dd>
    </dl>
  </dd>
</dl>
<h4 class="aspect">Links</h4>
<dl class="api-members">
  <dt class="name">av:on</dt>
  <dd class="meaning">The history on a day. A template with one variable, <span class="mono">day</span>. For example,
    <span class="mono">2022-02-14</span>.</dd>
  <dt class="name">av:between</dt>
  <dd class="meaning">The history of two days. A template with two variables, <span class="mono">from</span> and
    <span class="mono">to</span>.</dd>
</dl>
@template.site.apiExample(example = examples.of("act/history"))
<h4 class="aspect">The history on a day</h4>
<p>The same history, read for one day. It links to the history, <span class="mono">up</span>. It gives each fact that
  the History page of the act shows.</p>
<dl class="api-members">
  <dt class="name">day</dt>
  <dd class="meaning">The day asked. With two days, the second day.</dd>
  <dt class="name">first</dt>
  <dd class="meaning">The first of two days. Null for one day.</dd>
  <dt class="name">act</dt>
  <dd class="meaning">
    <p>How the act is cited and where it was published. It has:</p>
    <dl class="api-members">
      <dt class="name">celex</dt>
      <dd class="meaning">Its CELEX number.</dd>
      <dt class="name">cited</dt>
      <dd class="meaning">How it is cited. For example, <span class="mono">2022/1190</span>.</dd>
      <dt class="name">title, titleLanguage</dt>
      <dd class="meaning">Its title and the code of the language of the title. The title is in the language of the history if the
        catalogue has it in that language. If not, it is in English. Null if the catalogue has no title.</dd>
      <dt class="name">journal</dt>
      <dd class="meaning">Its place in the Official Journal: <span class="mono">series</span>, <span class="mono">number</span> or
        <span class="mono">issue</span>, the day <span class="mono">published</span>, and the
        <span class="mono">reference</span> as the Journal cites it. Null if the catalogue does not give it.</dd>
      <dt class="name">eurLex</dt>
      <dd class="meaning">Its address on EUR-Lex.</dd>
    </dl>
  </dd>
  <dt class="name">state</dt>
  <dd class="meaning">
    <p>The state of the act itself on the day, with the facts that give it. A fact that does not belong to the state
      is null. It has:</p>
    <dl class="api-members">
      <dt class="name">state</dt>
      <dd class="meaning"><span class="mono">not_in_force</span>: the act is not yet in force.
        <span class="mono">not_applying</span>: the act is in force, and it does not apply yet.
        <span class="mono">in_part</span>: the act applies in part.
        <span class="mono">applies</span>: the act applies.
        <span class="mono">applies_provisionally</span>: the act applies provisionally, before it enters into force. It
        is not yet in force.
        <span class="mono">no_longer_in_force</span>: the act is no longer in force.
        <span class="mono">not_known</span>: the data does not tell the state.</dd>
      <dt class="name">entryIntoForce</dt>
      <dd class="meaning">The entry into force, for an act that is not yet in force.</dd>
      <dt class="name">appliesFrom</dt>
      <dd class="meaning">The day from which the act applies, if it applies from one day.</dd>
      <dt class="name">appliesInFullFrom</dt>
      <dd class="meaning">The day from which the whole act applies, for an act that applies in part.</dd>
      <dt class="name">endOfValidity</dt>
      <dd class="meaning">The end of validity, for an act that is no longer in force.</dd>
      <dt class="name">repealedBy</dt>
      <dd class="meaning">The CELEX numbers of the acts that repealed it.</dd>
      <dt class="name">notKnownBecause</dt>
      <dd class="meaning">Why the data does not tell the state. For example, <span class="mono">a_clause_sets_the_day</span>.</dd>
    </dl>
  </dd>
  <dt class="name">repealedBy</dt>
  <dd class="meaning">The acts that repealed the act, each cited as <span class="mono">act</span> is.</dd>
  <dt class="name">dates</dt>
  <dd class="meaning">The dates of the act itself, as in the <a href="#amendments">amendments</a>.</dd>
  <dt class="name">unknownDays</dt>
  <dd class="meaning">The provisions that set a day from which the act applies, where the data does not give the day.</dd>
  <dt class="name">amendingActs</dt>
  <dd class="meaning">
    <p>Each amending act, oldest first, in its state on the day. Each has the members of <span class="mono">act</span>
      above, and:</p>
    <dl class="api-members">
      <dt class="name">state</dt>
      <dd class="meaning">Its state as a whole, as a code of the states above.</dd>
      <dt class="name">applies</dt>
      <dd class="meaning">How many of its changes apply.</dd>
      <dt class="name">notApplying</dt>
      <dd class="meaning">How many of its changes do not apply yet.</dd>
      <dt class="name">notKnown</dt>
      <dd class="meaning">How many of its changes have a state that the data does not tell.</dd>
      <dt class="name">changes</dt>
      <dd class="meaning">How many changes it makes to the text in the language.</dd>
      <dt class="name">applying</dt>
      <dd class="meaning">When it applies, as its dates tell. Null if the data has no dates of it. Its
        <span class="mono">kind</span> is <span class="mono">from</span> (it applies from one
        <span class="mono">day</span>), <span class="mono">from_more_than_one_day</span> (its parts apply from the
        <span class="mono">days</span>), <span class="mono">set_by</span> (a provision sets the day, and the data does
        not give it) or <span class="mono">in_force</span> (the data gives only the entry into force, as
        <span class="mono">day</span>). Its <span class="mono">dates</span> are as the dates of the act.</dd>
    </dl>
  </dd>
  <dt class="name">between</dt>
  <dd class="meaning">For two days: <span class="mono">textOnTheFirstDay</span>, <span class="mono">true</span> if the act has a text on the first day, and
    the CELEX numbers of the amending acts between the days, <span class="mono">amendingActs</span>. Null for one
    day.</dd>
  <dt class="name">corrigenda</dt>
  <dd class="meaning">The corrigenda of the act. Each has the members of <span class="mono">act</span> above, and
    <span class="mono">places</span>: the provisions that it corrects, in words.</dd>
</dl>
<h4 class="aspect">Links</h4>
<dl class="api-members">
  <dt class="name">av:amending</dt>
  <dd class="meaning">One amending act in the history on the day, with each of its changes. A template with one variable,
    <span class="mono">amending</span>: the CELEX number of the amending act. For example,
    <span class="mono">32019R0103</span>. The history of two days does not have this link.</dd>
  <dt class="name" id="provision">av:provision</dt>
  <dd class="meaning">The history of one provision of the text of the day. A template with one variable,
    <span class="mono">provision</span>: the path of the provision. For example, <span class="mono">art_6/par_2</span>.
    The history of two days does not have this link.</dd>
</dl>
@template.site.apiExample(example = examples.of("act/history-on"))
<h4 class="aspect">The history of two days</h4>
<p>The same members as the history on a day, for two days in their order. The <span class="mono">state</span> is
  null. The amending acts are in their state on the second day.</p>
@template.site.apiExample(example = examples.of("act/history-between"))
<h4 class="aspect">One amending act in the history on a day</h4>
<p>The state of one amending act on the day, and each of its changes to the text in the language with its state. It
  links to the history on the day, <span class="mono">up</span>. It gives each fact that the page of the amending
  act shows. An act that does not amend the act in the language answers 404.</p>
<dl class="api-members">
  <dt class="name">day</dt>
  <dd class="meaning">The day asked.</dd>
  <dt class="name">act</dt>
  <dd class="meaning">How the amending act is cited and where it was published, with the members of <span class="mono">act</span>
    above.</dd>
  <dt class="name">amends</dt>
  <dd class="meaning">The act that it amends, with the same members.</dd>
  <dt class="name">state, applies, notApplying, notKnown, applying</dt>
  <dd class="meaning">As the members of an amending act in the history on a day.</dd>
  <dt class="name">inTheOrderOfTheText</dt>
  <dd class="meaning"><span class="mono">true</span> if the changes are in the order of the text. They are in the order of the data while no text of the act
    is prepared.</dd>
  <dt class="name">wording</dt>
  <dd class="meaning">The two texts that show the wording of the changes: <span class="mono">from</span>, the date of the version
    before the first version with the amending act, and <span class="mono">to</span>, the date of that first
    version. The comparison of the two days shows each change. Null if no version has the amending act, or if one
    of the two texts is not prepared.</dd>
  <dt class="name">changes</dt>
  <dd class="meaning">
    <p>Each change of the amending act to the text in the language. Each has:</p>
    <dl class="api-members">
      <dt class="name">place</dt>
      <dd class="meaning">Where, in words. For example, <span class="mono">Article 3, point 8</span>. Empty where the data has no
        name.</dd>
      <dt class="name">location</dt>
      <dd class="meaning">Where, as Cellar codes it.</dd>
      <dt class="name">role</dt>
      <dd class="meaning">What the act did: <span class="mono">replacement</span>, <span class="mono">addition</span>,
        <span class="mono">deletion</span>, <span class="mono">repeal</span>, <span class="mono">amendment</span>,
        <span class="mono">extension</span>, <span class="mono">suspension</span>,
        <span class="mono">deferral</span> or <span class="mono">other</span>.</dd>
      <dt class="name">from, until, languages</dt>
      <dd class="meaning">As the members of an amendment: the days as Cellar has them, and the only languages that it changes.</dd>
      <dt class="name">appliesFrom</dt>
      <dd class="meaning">The day from which the change applies, as the dates of the amending act tell. Null if the data does not
        give one day.</dd>
      <dt class="name">state</dt>
      <dd class="meaning">The state of the change on the day, with the members of <span class="mono">state</span> above.</dd>
      <dt class="name">occurrences</dt>
      <dd class="meaning">The eIds of the occurrences of the two texts that are the change. Empty if the two texts are not
        prepared.</dd>
    </dl>
  </dd>
  <dt class="name">parts</dt>
  <dd class="meaning">The changes by the day from which they apply, in the order of the days. Each has
    <span class="mono">from</span>, the day, <span class="mono">changes</span>, how many changes apply from it, and
    <span class="mono">state</span>, the state on the day of a change that applies from it. The changes with no
    such day are last, with a null <span class="mono">from</span> and a null <span class="mono">state</span>.</dd>
  <dt class="name">otherActs</dt>
  <dd class="meaning">The CELEX numbers of the other acts that the first version with the amending act has.</dd>
  <dt class="name">corrigenda</dt>
  <dd class="meaning">The corrigenda of the amending act, as the corrigenda of the act above.</dd>
</dl>
@template.site.apiExample(example = examples.of("act/history-amending"))
<h4 class="aspect">The history of one provision on a day</h4>
<p>The acts that changed one provision of the text of the day, each with the state of its change on the day. It links
  to the history on the day, <span class="mono">up</span>. It gives each fact that the history of the provision on the
  Read page shows. The path of the provision is one of these:</p>
<ul>
  <li>The eId of a provision of the text. For example, <span class="mono">art_6/par_2</span>.</li>
  <li><span class="mono">deleted/</span> and the eId of a deleted provision that the text keeps. For example,
    <span class="mono">deleted/anx/pnt_6.1.3</span>. The text can also have a provision with the same eId that an act
    inserted after the deletion. Each of the two has its own history, and a change is not in the two histories.</li>
  <li><span class="mono">title</span>: the title of the act.</li>
</ul>
<p>A path that the text of the day does not have answers 404. A text that is not prepared answers 404.</p>
<dl class="api-members">
  <dt class="name">day</dt>
  <dd class="meaning">The day asked.</dd>
  <dt class="name">provision</dt>
  <dd class="meaning">The path of the provision.</dd>
  <dt class="name">text</dt>
  <dd class="meaning">The date of the version that has the provision in its text.</dd>
  <dt class="name">name</dt>
  <dd class="meaning">The provision, as a change of it names it. For example, <span class="mono">article 6 paragraph 2</span>.
    Null if no change names it.</dd>
  <dt class="name">changes</dt>
  <dd class="meaning">
    <p>Each change that Cellar annotates at the provision, newest act first. Each has:</p>
    <dl class="api-members">
      <dt class="name">act</dt>
      <dd class="meaning">How the act that made it is cited and where it was published, with the members of
        <span class="mono">act</span> above.</dd>
      <dt class="name">place, location, role, from, until</dt>
      <dd class="meaning">As the members of a change of an amending act.</dd>
      <dt class="name">appliesFrom, state</dt>
      <dd class="meaning">As the members of a change of an amending act.</dd>
      <dt class="name">applying</dt>
      <dd class="meaning">When its act applies, as the member of an amending act in the history on a day.</dd>
    </dl>
  </dd>
  <dt class="name">deletedBy</dt>
  <dd class="meaning">For a deleted provision that the text keeps: each act that deleted it, where Cellar has no change
    of that act at it, newest first. The tag of the kept deletion names the act. Each has <span class="mono">act</span>,
    <span class="mono">appliesFrom</span>, <span class="mono">state</span> and <span class="mono">applying</span>, as a
    change has them. The day is from the change of the act at the provision that holds the deleted provision. Empty
    for each other provision.</dd>
  <dt class="name">tagged</dt>
  <dd class="meaning">Each act that the text tags the provision with, and that has no change in
    <span class="mono">changes</span>, newest first. The data does not say what it did. Each has the members of a
    deletion.</dd>
  <dt class="name">firstText</dt>
  <dd class="meaning">The date of the first prepared text that has the provision, where the data names no act for it.
    Null if the data names an act.</dd>
  <dt class="name">integrating</dt>
  <dd class="meaning">The date of the first version with each amending act of the history, in their order.</dd>
</dl>
@template.site.apiExample(example = examples.of("act/history-provision"))
