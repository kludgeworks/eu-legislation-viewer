@import java.time.LocalDate
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
@import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalRenderer
@import java.util.List
@param Words words
@param List<DifferencesView.Shown> shown
@param LegalRenderer html
@param CompareAddress page
@param LocalDate from
@param LocalDate to
<%-- Shows the wording of one provision on the two days of a comparison, side by side. The Compare
     page of one provision loads it. The column heads name the two days (from, to). Each difference
     at the provision is a row, as in the Synopsis: words that it lost are struck through under the
     earlier day, and words that it gained are underlined under the later day. Where a text does not
     have the provision, the cell says so. An annex inserted whole is a box that shows its size
     (components/annexFold.jte). If the provision is the same in both texts, a line says so. --%>
@if(shown.isEmpty())
  <p class="hint">${words.say("sides.same")}</p>
@else
  <div class="ledger legal-text legal-text-consolidated" data-columns="two" role="table" aria-label="${words.text("sides.label")}">
    <div class="ledger-head" role="row"><div class="column" role="columnheader">${words.say("sides.on")}<span class="day">${words.say(Message.of("date.plain").with("day", from))}</span></div><div class="column" role="columnheader">${words.say("sides.on")}<span class="day">${words.say(Message.of("date.plain").with("day", to))}</span></div></div>
    @for(var each : shown)
      !{var occurrence = (each.kind().equals("deleted") ? html.deleted() : html).element(each.folded(page));}
      <div class="ledger-row" data-kind="${each.kind()}" role="row">
        <div class="from cell" role="cell">@if(each.kind().equals("inserted"))<p class="absent">${words.say("difference.absent")}</p>@else${occurrence}@endif</div>
        <div class="to cell" role="cell">@if(each.kind().equals("deleted"))<p class="absent">${words.say("difference.absent")}</p>@elseif(each.annexInserted())@template.comparison.components.annexFold(words = words, shown = each, page = page)@else${occurrence}@endif</div>
      </div>
    @endfor
  </div>
@endif
