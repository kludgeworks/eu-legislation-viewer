@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.SidenoteView
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference.Sibling
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
@import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
@import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalRenderer
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@param Words words
@param Sibling occurrence
@param Element element
@param SidenoteView.History history = null
@param LegalRenderer html
<%-- Shows a difference's neighbour in the Synopsis ledger. The neighbour is an occurrence that is the
     same in both texts. Both columns show it as the later text has it. The last column shows, in
     grey, what last made the occurrence as it is and when that change applies. --%>
<div class="ledger-row" data-kind="same" role="row">
  <div class="provision cell" role="cell">${DifferencesView.cited(occurrence)}</div>
  <div class="from cell" role="cell">${html.element(element)}</div>
  <div class="to cell" role="cell">${html.element(element)}</div>
  <div class="history cell" role="cell">@if(history != null)${words.say(history.said())}@if(history.applies() != null) · ${words.say(history.applies())}@endif@endif</div>
</div>
