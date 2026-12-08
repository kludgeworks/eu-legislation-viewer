@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HistoryPage
@import gg.jte.support.ForSupport
@param Words words
@param HistoryPage page
<%-- The amending acts of an act, oldest first, in a table. Each row has the act, its Official
     Journal link and its subject, its state on the day with its dates and the clause, and a link to
     its changes. With two days, the rows are the acts between the days, and a link shows all.
     Amber is only on a row with a change that does not apply on the day. --%>
<section class="amending-acts">
  <div class="head">
    <h2 class="title" id="amending">${words.say(page instanceof HistoryPage.BetweenTwoDays ? "history.acts.heading.between" : "history.acts.heading")}</h2>
    @if(page instanceof HistoryPage.BetweenTwoDays between)<a href="${between.showAll()}">${words.say(Message.of("history.acts.all").with("count", page.all()))}</a>@endif
  </div>
  @if(page.rows().isEmpty())
    <p class="none">${words.say(page.all() == 0 ? "history.acts.none" : "history.acts.none.between")}</p>
  @else
    <table class="acts" aria-labelledby="amending">
      <thead><tr><th class="column" scope="col">${words.say("history.acts.act")}</th><th class="column" scope="col">${words.say(Message.of("history.acts.state").with("day", page.day()))}</th><th class="column" scope="col">${words.say("history.acts.changes")}</th></tr></thead>
      <tbody>
        @for(var row : page.rows())
          <tr>
            <th class="cell act" scope="row">
              <span class="cited">${row.act().cited()}</span> · @template.catalogue.components.journalLink(words = words, href = row.act().eurLex().toString(), journal = row.act().journal())
              @if(row.subject() != null)<p class="subject" lang="${row.subjectLanguage()}">${row.subject()}</p>@endif
            </th>
            <td class="cell">
              <span class="stands" data-tone="${row.tone()}">${words.say(row.state())}</span>
              <p class="dates">${words.say(row.dates())}</p>
              @if(!row.counts().isEmpty())<p class="dates counts">@for(var count : ForSupport.of(row.counts()))${words.say(count.get())}@if(!count.isLast()) · @endif@endfor</p>@endif
            </td>
            <td class="cell changes"><a href="${row.href()}">${words.say(Message.of("history.acts.changes.count").with("count", row.changes()))}</a></td>
          </tr>
        @endfor
      </tbody>
    </table>
  @endif
</section>
