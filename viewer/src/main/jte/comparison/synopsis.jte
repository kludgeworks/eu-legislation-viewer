@import java.time.LocalDate
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenotePieces
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ControlsView
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenoteView
@import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalRenderer
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
@import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
@import java.util.List
@import java.util.Map
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@param Words words
@param DifferencesView differences
@param OutlineView outline
@param Map<Integer, SidenoteView> sidenotes
@param SidenotePieces pieces
@param Map<String, Element> neighbours
@param Map<String, SidenoteView.History> histories
@param LegalRenderer html
@param LocalDate from
@param LocalDate to
@param List<ControlsView.ViewLink> views
@param String same = ""
@param CompareAddress page
<%-- Shows a comparison's Synopsis view. The controls come first. Then a ledger aligns the two
     texts by provision. The column heads name the two days: "From · the law
     on 22 March 2026".
     Each provision that differs is a row, with its occurrence and its edits in both texts. Words that it lost are
     struck through in From. Words that it gained are underlined in To. "Not in the text on this day" shows
     where a text does not have the provision. The last column says what changed it, as a sidenote
     says it (sidenotes, by number). The ↑ and ↓ links go to the difference before and after.
     The opening of the occurrence that holds the differences is a row of context.
     Before each difference come the occurrences of its parent occurrence that are the same in both texts. The
     occurrence next to the difference is a row, as the later text has it (neighbours, by eId). That row also says what last made the occurrence as it is
     (histories). The occurrences between them are in a fold. Occurrences that an act filter leaves out are
     also in a fold. In a changed table, runs of rows that are the same in both texts are folded,
     and load from the difference's own address (page) when the reader opens them. An annex
     inserted whole is a fold that loads from there too (components/annexFold.jte).
     The later text's outline is beside the view, with a count of differences for each occurrence. --%>
!{var total = differences.numbers().size();}
<div class="outlined">
<act-outline>
<nav class="outline counted" aria-label="${words.text("outline.label")}">
  @template.comparison.outlinehead(words = words, total = differences.numbers().size())
  @template.comparison.outlinerail(words = words, outline = outline, total = differences.numbers().size())
  @template.comparison.outline(words = words, entries = outline.entries())
</nav>
</act-outline>
<div class="differences" data-view="synopsis">
  @template.comparison.sidenotepieces(words = words, pieces = pieces)
  @template.comparison.components.controls(words = words, differences = differences, views = views, legend = ControlsView.legend(differences, sidenotes))
  <div class="ledger legal-text legal-text-consolidated" role="table" aria-label="${words.text("synopsis.label")}">
    <div class="ledger-head" role="row"><div class="column" role="columnheader">${words.say("synopsis.provision")}</div><div class="column" role="columnheader">${words.say("synopsis.from")}<span class="day">${words.say(Message.of("synopsis.day").with("day", from))}</span></div><div class="column" role="columnheader">${words.say("synopsis.to")}<span class="day">${words.say(Message.of("synopsis.day").with("day", to))}</span></div><div class="column" role="columnheader">${words.say("synopsis.what")}</div></div>
    @for(var passage : differences.passages())
      @if(passage instanceof DifferencesView.Fold fold && fold.beside().stream().allMatch(occurrence -> neighbours.containsKey(occurrence.eId())))
        !{var between = fold.between();}
        @for(var each : fold.beside())
          @template.comparison.neighbour(words = words, occurrence = each, element = neighbours.get(each.eId()), history = histories.get(each.eId()), html = html)
          @if(between != null && each == fold.beside().getFirst())
            @template.comparison.ledgerfold(words = words, fold = between, same = same)
          @endif
        @endfor
      @elseif(passage instanceof DifferencesView.Fold fold)
        @template.comparison.ledgerfold(words = words, fold = fold, same = same)
      @elseif(passage instanceof DifferencesView.Lead lead)
        <div class="ledger-row" data-kind="lead" role="row"><div class="cell" role="cell"></div><div class="from cell" role="cell">${html.element(lead.occurrence())}</div><div class="to cell" role="cell">${html.element(lead.occurrence())}</div><div class="cell" role="cell"></div></div>
      @elseif(passage instanceof DifferencesView.Shown shown)
        !{var sidenote = sidenotes.get(shown.number());}
        !{var occurrence = (shown.kind().equals("deleted") ? html.deleted() : html).element(shown.folded(page));}
        <div class="ledger-row${sidenote != null && sidenote.attribution().corrected() ? " corrected" : ""}" data-kind="${shown.kind()}" role="row" id="difference-${shown.number()}">
          <div class="provision cell" role="cell">${shown.cited()}<span class="n">${words.say(Message.of("synopsis.number").with("number", shown.number()).with("total", total))}</span></div>
          <div class="from cell" role="cell">@if(shown.kind().equals("inserted"))<p class="absent">${words.say("difference.absent")}</p>@else${occurrence}@endif</div>
          <div class="to cell" role="cell">@if(shown.kind().equals("deleted"))<p class="absent">${words.say("difference.absent")}</p>@elseif(shown.annexInserted())@template.comparison.components.annexFold(words = words, shown = shown, page = page)@else${occurrence}@endif</div>
          <div class="what cell" role="cell">
            @template.comparison.components.sidenote(words = words, shown = shown, sidenote = sidenote, pieces = pieces, named = false)
            <nav class="moves" aria-label="${words.text("differences.moves")}">@if(shown.number() > 1)<a class="move" href="#difference-${shown.number() - 1}" aria-label="${words.text("differences.previous")}">↑</a>@else<span class="none" aria-hidden="true">↑</span>@endif@if(shown.number() < total)<a class="move" href="#difference-${shown.number() + 1}" aria-label="${words.text("differences.next")}">↓</a>@else<span class="none" aria-hidden="true">↓</span>@endif</nav>
          </div>
        </div>
      @endif
    @endfor
  </div>
</div>
</div>
