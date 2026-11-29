@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenotePieces
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenoteView
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@param Words words
@param DifferencesView.Shown shown
@param SidenoteView sidenote = null
@param SidenotePieces pieces = null
@param boolean named = true
<%-- The sidenote of a difference: its number and its occurrence, what happened, which acts made it
     and when each applies. The Differences view and the Whole text view have it beside the
     difference. The Synopsis has it in the last column, and names the occurrence in its own column
     (named false). Its bar has the colour of the kind of the difference. Where a change does not
     apply on the later day of the comparison yet, the bar is amber and a line says so. --%>
<aside class="sidenote" data-kind="${shown.kind()}" data-tone="${sidenote != null && sidenote.prospective() != null ? "warn" : null}">
<b class="number">${shown.number()}</b>@if(named && shown.named() != null) <span class="named">${words.say(shown.named())}</span>@endif
<%-- The hover of who made it lists how the acts were published. If the view sends it once for all
     the sidenotes (pieces), js/sidenotes.js sets it from there. --%>
!{var published = pieces == null || sidenote == null ? null : pieces.published(sidenote);}
@if(sidenote != null && sidenote.made() != null)@if(published != null)<made-by class="made" data-published="${published}">${words.say(sidenote.made())}</made-by>@else<span class="made" title="${sidenote.published()}">${words.say(sidenote.made())}</span>@endif@endif
<%-- Shows what happened, unless the line about who made it already says it all. Example:
     "Inserted by 2019/1583". --%>
@if(sidenote == null || (sidenote.made() == null && sidenote.cells().isEmpty()))<span class="label">${words.say(shown.label())}</span>@endif
<%-- A change of the difference does not apply on the later day of the comparison yet: a
     prospective amendment. --%>
@if(sidenote != null && sidenote.prospective() != null)<span class="prospective">${words.say(sidenote.prospective())}</span>@endif
@if(sidenote != null)
  <%-- Shows one date line for each act, and each line starts with the act. Six or more lines go
     into a fold. If the view sends them once for all the sidenotes (pieces), js/sidenotes.js fills
     the fold from there when the reader opens it. --%>
  !{var dates = pieces == null ? null : pieces.dates(sidenote);}
  @if(dates != null)
    <shared-dates data-dates="${dates}"><details class="dates"><summary class="dates-line">${words.say(Message.of("sidenote.dates").with("count", sidenote.dates().size()))} · <span class="show">${words.say("sidenote.dates.show")}</span></summary></details></shared-dates>
  @elseif(sidenote.dates().size() >= SidenotePieces.FOLDED)
    <details class="dates"><summary class="dates-line">${words.say(Message.of("sidenote.dates").with("count", sidenote.dates().size()))} · <span class="show">${words.say("sidenote.dates.show")}</span></summary>
      @for(var applies : sidenote.dates())
        <span class="applies">${words.say(applies)}</span>
      @endfor
    </details>
  @else
    @for(var applies : sidenote.dates())
      <span class="applies">${words.say(applies)}</span>
    @endfor
  @endif
  @if(!sidenote.cells().isEmpty())
    <ul class="cell-notes">
      @for(var cell : sidenote.cells())
        !{var cellPublished = pieces == null ? null : pieces.published(cell);}
        !{var cellDates = pieces == null ? null : pieces.dates(cell);}
        <li class="cell-note" data-cell="${cell.cellId()}">
          @if(cellPublished != null)<made-by class="made" data-published="${cellPublished}">${words.say(cell.made())}</made-by>@else<span class="made" title="${cell.published()}">${words.say(cell.made())}</span>@endif
          @if(cell.prospective() != null)<span class="prospective">${words.say(cell.prospective())}</span>@endif
          @if(cellDates != null)
            <shared-dates data-dates="${cellDates}"><details class="dates"><summary class="dates-line">${words.say(Message.of("sidenote.dates").with("count", cell.dates().size()))} · <span class="show">${words.say("sidenote.dates.show")}</span></summary></details></shared-dates>
          @elseif(cell.dates().size() >= SidenotePieces.FOLDED)
            <details class="dates"><summary class="dates-line">${words.say(Message.of("sidenote.dates").with("count", cell.dates().size()))} · <span class="show">${words.say("sidenote.dates.show")}</span></summary>
              @for(var applies : cell.dates())
                <span class="applies">${words.say(applies)}</span>
              @endfor
            </details>
          @else
            @for(var applies : cell.dates())
              <span class="applies">${words.say(applies)}</span>
            @endfor
          @endif
        </li>
      @endfor
    </ul>
  @endif
@endif
</aside>
