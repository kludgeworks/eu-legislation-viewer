@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HistoryPage
@import java.util.List
@param Words words
@param List<HistoryPage.Corrigendum> corrigenda
<%-- A list of corrigenda: each with the day the Official Journal published it, its link, and the
     provisions that it corrects, where the data lists them. The heading of the list is the
     element with the id "corrigenda". --%>
<ul class="corrigenda" aria-labelledby="corrigenda">
  @for(var each : corrigenda)
    <li class="corrigendum">
      <span class="cited">${each.cited()}</span>
      @if(each.journal() != null) · ${words.say(Message.of("history.corrigenda.published").with("day", each.journal().published()))}@endif
      · @template.catalogue.components.journalLink(words = words, href = each.eurLex(), journal = each.journal())
      @if(!each.places().isEmpty())<p class="places">${String.join(", ", each.places())}</p>@endif
    </li>
  @endfor
</ul>
