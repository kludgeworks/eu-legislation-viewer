@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenotePieces
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenoteView
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@param Words words
@param DifferencesView.Shown shown
@param SidenoteView sidenote = null
@param gg.jte.Content occurrence
@param CompareAddress page
@param SidenotePieces pieces = null
<%-- Shows a provision that differs, as the Changes and Whole text views show it. It has a number,
     its occurrence as it reads with its edits (occurrence), and a sidenote beside it (components/sidenote.jte).
     It has an amber bar
     when a change does not apply on the later day of the comparison yet. Its edits are a
     correction's when corrigenda alone made it. An annex inserted whole is a box that shows its
     size and loads its outline or the annex itself when the reader asks (components/annexFold.jte). --%>
<section class="difference${sidenote != null && sidenote.attribution().corrected() ? " corrected" : ""}" data-kind="${shown.kind()}" id="difference-${shown.number()}">
  <sup class="difference-number">${shown.number()}</sup>
  @template.comparison.components.sidenote(words = words, shown = shown, sidenote = sidenote, pieces = pieces)
  @if(shown.annexInserted())
    @template.comparison.components.annexFold(words = words, shown = shown, page = page)
  @else
    ${occurrence}
  @endif
</section>
