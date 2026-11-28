@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AmendingPage
@param Words words
@param AmendingPage.Sequence sequence
@param boolean open
<%-- One sequence of the changes of an amending act: changes that follow each other in the text
     and have the same state. The sequence says the state, the date and the clause one time, and
     then lists its provisions. Under a provision is the wording of its change: the provision as it
     reads in the first text with the act, with the inserted and the deleted words shown. htmx
     loads it from the comparison module when the fold of the provision opens. The folds are open
     when the page has few changes, and then htmx loads each wording when the page loads: a fold
     that is open at the start gives no toggle event that htmx gets. A provision whose wording the
     texts do not give shows by its name only. Each change has an anchor, so the history of a
     provision on Read can link to it. A sequence that does not apply on the day has an amber bar.
     A sequence that applies has no bar. Where the data does not give the day, the bar is grey and
     broken. --%>
<section class="change-sequence ${sequence.tone()}">
  @if(sequence.statement() != null)<p class="statement">${words.say(sequence.statement())} <span class="size">${words.say(Message.of("provisions.count").with("count", sequence.changes().size()))}</span></p>@endif
  <ul class="changes" data-worded="${sequence.worded()}">
    @for(var change : sequence.changes())
      @if(change.wording() != null)
        <li class="change" id="${change.anchor()}">
          <details class="wording" open="${open}" hx-get="${change.wording()}" hx-trigger="${open ? "load" : "toggle once"}" hx-target="find .wording-text" hx-swap="innerHTML">
            <summary class="name"><span class="place">${change.place()}</span> <span class="made">${words.say(change.made())}</span><span class="show"> · <u class="word">${words.say("amending.wording")}</u></span></summary>
            <div class="wording-text"><p class="hint">${words.say("fold.loading")}</p></div>
          </details>
        </li>
      @else
        <li class="change" id="${change.anchor()}"><span class="place">${change.place()}</span> <span class="made">${words.say(change.made())}</span></li>
      @endif
    @endfor
  </ul>
</section>
