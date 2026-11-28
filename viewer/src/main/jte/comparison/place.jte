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
@param Message lead = null
<%-- Shows the differences at one place of a comparison: the wording of one change of an amending
     act. The page of an amending act loads it under the provision. Each difference shows as it
     reads, with the inserted and the deleted words shown, as in the Differences view. It has no
     sidenote, because the page says the act and the state. An annex inserted whole is a box that
     shows its size (components/annexFold.jte). If the place is the same in both texts, a line says so.
     A chapter that an annex keeps flat has only its heading. For it, the fragment shows the differences
     in its points and its attachments that the text tags with the act, and a line says so
     (lead). --%>
@if(shown.isEmpty())
  <p class="hint">${words.say("place.same")}</p>
@else
  @if(lead != null)
    <p class="hint">${words.say(lead)}</p>
  @endif
  <div class="book legal-text legal-text-consolidated">
    @for(var each : shown)
      <div class="place-difference difference-${each.kind()}">
        @if(each.annexInserted())
          @template.comparison.components.annexFold(words = words, shown = each, page = page)
        @else
          ${(each.kind().equals("deleted") ? html.deleted() : html).element(each.folded(page))}
        @endif
      </div>
    @endfor
  </div>
@endif
