@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ProvisionView
@param ProvisionView provision
@param dev.groknull.kludgeworks.eu.legislation.viewer.site.Words words
<%-- Shows the history of one provision: the acts that changed it. The provision is a provision of
     the text, a deleted provision that the text keeps, or the title of the act. ProvisionView
     supplies the data. js/tags.js loads it into the text of the Read page, below the provision,
     below the block of the deleted provision, or below the title. One line is for one
     change, newest act first: the act as a link to its page, what it did, the state of the change
     on the day with the date and the clause, and a link to the change on the page of the act. A
     change that does not apply on the day has an amber bar. Where the data names no act, the box
     says so, with a link to the first text that has the provision. If two or more amending acts
     changed the provision, a link opens the comparison of its wording before the first of them and after the last. --%>
<aside class="provision-history" aria-label="${words.text(provision.heading())}">
  <p class="provision-head"><b>${words.say(provision.heading())}</b>@if(provision.count() != null) · ${words.say(provision.count())}@endif</p>
  @if(!provision.lines().isEmpty())
    <ul class="provision-changes">
      @for(var line : provision.lines())
        <li class="provision-change" data-tone="${line.tone()}"><b>@if(line.href() != null)<a class="provision-ref" href="${line.href()}">${line.act()}</a>@else${line.act()}@endif</b> ${words.say(line.words())}@if(line.statement() != null) ${words.say(line.statement())}@endif@if(line.change() != null) <a class="provision-ref" href="${line.change()}">${words.say("change.see")}</a>@endif</li>
      @endfor
    </ul>
  @endif
  @if(provision.unknown() != null)
    <p class="provision-said">${words.say(provision.unknown().words())}@if(provision.unknown().href() != null && provision.unknown().link() != null) <a class="provision-ref" href="${provision.unknown().href()}" rel="external">${words.say(provision.unknown().link())}<span aria-hidden="true"> ↗</span><span class="visually-hidden"> ${words.say("journal.opens")}</span></a>@endif</p>
  @endif
  @if(provision.compare() != null)
    <p class="provision-said"><a class="button" href="${provision.compare()}">${words.say("provision.compare")}</a></p>
  @endif
</aside>
