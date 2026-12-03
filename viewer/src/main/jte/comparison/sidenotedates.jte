@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenotePieces
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import java.util.List
@param Words words
@param List<Message> dates
@param String shared = null
<%-- The date lines of a sidenote, or of one cell line of a sidenote: one line for each act, and
     each line starts with the act. Six or more lines go into a fold. If the view sends the lines
     once for all the sidenotes (shared), js/sidenotes.js fills the fold from there when the reader
     opens it. --%>
@if(shared != null)
  <shared-dates data-dates="${shared}"><details class="dates"><summary class="dates-line">${words.say(Message.of("sidenote.dates").with("count", dates.size()))} · <span class="show">${words.say("sidenote.dates.show")}</span></summary></details></shared-dates>
@elseif(dates.size() >= SidenotePieces.FOLDED)
  <details class="dates"><summary class="dates-line">${words.say(Message.of("sidenote.dates").with("count", dates.size()))} · <span class="show">${words.say("sidenote.dates.show")}</span></summary>
    @for(var applies : dates)
      <span class="applies">${words.say(applies)}</span>
    @endfor
  </details>
@else
  @for(var applies : dates)
    <span class="applies">${words.say(applies)}</span>
  @endfor
@endif
