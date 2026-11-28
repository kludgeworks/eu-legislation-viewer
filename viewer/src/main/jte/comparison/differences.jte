@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenotePieces
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.OutlineView
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.ControlsView
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenoteView
@import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalRenderer
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
@import java.util.List
@import java.util.Map
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@param Words words
@param DifferencesView differences
@param OutlineView outline
@param Map<Integer, SidenoteView> sidenotes
@param SidenotePieces pieces
@param LegalRenderer html
@param String occurrences
@param CompareAddress page
@param List<ControlsView.ViewLink> views
<%-- Shows a comparison's Differences view on an act's page. The controls come first. They show how
     many differences there are and of what kind. Then each provision that differs shows as it reads,
     with its edits and a number beside it. A sidenote beside each provision says what
     happened, which acts made the change and when each applies. It also says what the provision was
     before. The sidenotes map is keyed by difference number.
     Occurrences before a difference that are the same in both texts are in a fold. When the reader opens
     the fold, htmx loads them from the content module through the occurrences address, by eId. In a
     changed table, runs of rows that are the same in both texts are folded too, and an annex
     inserted whole shows only its size. These load from the difference's own address (page) when
     the reader opens them. The
     opening of the occurrence that holds a difference shows as context. The later text's outline is beside
     the view, with a count of differences for each occurrence. Compare has no act filter: the view shows the
     changes of all acts. --%>
<div class="outlined">
<act-outline>
<nav class="outline counted" aria-label="${words.text("outline.label")}">
  @template.comparison.outlinehead(words = words, total = differences.numbers().size())
  @template.comparison.outlinerail(words = words, outline = outline, total = differences.numbers().size())
  @template.comparison.outline(words = words, entries = outline.entries())
</nav>
</act-outline>
<div class="differences" data-view="differences">
  @template.comparison.sidenotepieces(words = words, pieces = pieces)
  @template.comparison.components.controls(words = words, differences = differences, views = views, legend = ControlsView.legend(differences, sidenotes))
  <div class="book legal-text legal-text-consolidated">
    @for(var passage : differences.passages())
      @if(passage instanceof DifferencesView.Fold fold)
        <details class="fold" hx-get="${occurrences}?${fold.query()}" hx-trigger="toggle once" hx-target="find .fold-text" hx-swap="innerHTML">
          <summary class="fold-line">${words.say(fold.said())}<span class="show"> · <u class="shows">${words.say("fold.show")}</u></span></summary>
          <div class="fold-text"><p class="status">${words.say("fold.loading")}</p></div>
        </details>
      @elseif(passage instanceof DifferencesView.Lead lead)
        <div class="lead">${html.element(lead.occurrence())}</div>
      @elseif(passage instanceof DifferencesView.Shown shown)
        !{var sidenote = sidenotes.get(shown.number());}
        @template.comparison.difference(words = words, shown = shown, sidenote = sidenote, occurrence = (shown.kind().equals("deleted") ? html.deleted() : html).element(shown.folded(page)), page = page, pieces = pieces)
      @endif
    @endfor
  </div>
</div>
</div>
