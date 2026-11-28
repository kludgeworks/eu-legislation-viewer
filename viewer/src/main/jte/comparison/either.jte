@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Message
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.CompareAddress
@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.DifferencesView
@import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalRenderer
@import java.util.List
@param Words words
@param Message heading
@param List<DifferencesView.Shown> shown
@param boolean open
@param LegalRenderer html
@param CompareAddress page
<%-- Shows the differences that the act of a page or another act of its version made, where the
     data does not say which. The page of an amending act loads it under its own changes. The
     heading names the acts: "By this act or by 2019/413". Each difference has the name of its
     provision, what happened to it, and its wording with the inserted and the deleted words
     shown. The bar beside the list is grey and broken, as for all that the data does not tell.
     The wording is in a fold. The folds are open if the list has few changes, as on the page
     that loads the fragment. The list is a sequence of that page, and has its stylesheet
     (change-sequence.css). If there is no such difference, the fragment is empty and stays hidden. --%>
@if(shown.isEmpty())
  <div class="either" hidden></div>
@else
  <h2 class="title" id="either-head">${words.say(heading)}</h2>
  <section class="change-sequence unknown" aria-labelledby="either-head">
    <p class="statement">${words.say("either.statement")} <span class="size">${words.say(Message.of("provisions.count").with("count", shown.size()))}</span></p>
    <ul class="changes" data-worded="true">
      @for(var each : shown)
        <li class="change">
          <details class="wording" open="${open}">
            <summary class="name"><span class="place">${words.say(each.place())}</span> <span class="made">${words.say(each.made())}</span><span class="show"> · <u class="word">${words.say("amending.wording")}</u></span></summary>
            <div class="wording-text book legal-text legal-text-consolidated">
              <div class="place-difference difference-${each.kind()}">
                @if(each.annexInserted())
                  @template.comparison.components.annexFold(words = words, shown = each, page = page)
                @else
                  ${(each.kind().equals("deleted") ? html.deleted() : html).element(each.folded(page))}
                @endif
              </div>
            </div>
          </details>
        </li>
      @endfor
    </ul>
  </section>
@endif
