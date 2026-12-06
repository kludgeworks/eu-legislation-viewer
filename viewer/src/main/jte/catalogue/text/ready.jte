@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ReadPage
@param ReadPage.TextRegion.Ready ready
@param dev.groknull.kludgeworks.eu.legislation.viewer.site.Words words
<%-- Shows the built text with its outline beside it. htmx loads the text from the content module.
     The outline follows the reader (js/outline.js): it marks the section in view and names it in
     its head. Without the script, the head names nothing. An outline with no entries shows one
     status line in place of the list. The outline is the outline of the text,
     so the page keeps it with the text (hx-preserve): the entries that the reader opened stay
     open when the day changes.
     The tags are in the text, which the content module renders without the act. The
     hidden list holds, for each amending act, when it applies; js/tags.js reads it for each
     tag's hover. A click on a tag opens the history of its provision under the provision: the
     acts that changed it. The tag of a deleted provision that the text keeps opens the history of
     that provision below its block, and a tag in the title opens the history of the title.
     <provision-links> has the address of that history, and lists the provisions that have a
     history and can have no tag, by their paths: the eId, or "title"; js/tags.js gives each of
     these a hollow sign, ▽, in the place of the tag.
     Where the text is not the law on the day, <divergence-notes> lists the divergence notes, and
     js/divergence-notes.js puts them on the text when it arrives. A prospective amendment, a change
     that does not apply on the day, gets an amber bar and a short divergence note with the act. A pending
     amendment, a change that the text does not show, gets one grey divergence note, "Not in this text", at its
     place. Each act is a link to its page. The outline gets a dot on each entry that has a divergence note. --%>
<div id="text" class="text-slot outlined read-text">
  <act-outline id="outline-${ready.key()}" hx-preserve>
  <nav class="outline" aria-label="${words.text("outline.label")}">
    <div class="outline-top">
      <p class="outline-head">${words.say("outline.label")}</p>
      <p class="outline-follow" hidden><span class="where"></span></p>
    </div>
    @if(ready.outline().entries().isEmpty())
      <p class="status">${words.say("outline.none")}</p>
    @else
      @template.catalogue.outline(entries = ready.outline().entries(), open = true, words = words)
    @endif
  </nav>
  </act-outline>
  <div class="tags" hidden>
    @for(var tag : ready.tags().tags())
      <span data-act="${tag.act()}" data-applies="${tag.applies() == null ? null : words.text(tag.applies())}"></span>
    @endfor
  </div>
  <provision-links hidden data-href="${ready.provision()}">
    @for(var provision : ready.provisions())
      <span data-provision="${provision}"></span>
    @endfor
  </provision-links>
  <divergence-notes class="declared" hidden>
    @for(var divergenceNote : ready.divergenceNotes().divergenceNotes())
      @if(divergenceNote.pending())
        <p class="pending-note" data-occurrence="${divergenceNote.occurrence()}" data-end="${divergenceNote.holds()}"><span class="pending-note-kind">${words.say("note.notInText")}</span>@if(divergenceNote.words() != null)${words.say(divergenceNote.words())}@endif · <a class="act" href="${divergenceNote.href()}">${divergenceNote.act()}</a></p>
      @else
        <p class="prospective-note" data-occurrence="${divergenceNote.occurrence()}" data-heading="${divergenceNote.holds()}"><a class="act" href="${divergenceNote.href()}">${divergenceNote.act()}</a> · ${words.say(divergenceNote.words())}</p>
      @endif
    @endfor
  </divergence-notes>
  <%-- If the request for the text times out or its connection fails, htmx swaps nothing.
       js/loading.js then shows the failure from the template: what failed, Try again (the page
       again), and the version on EUR-Lex. --%>
  <div id="${ready.key()}" class="text-column" hx-preserve hx-get="${ready.content()}" hx-trigger="load" hx-swap="innerHTML">
    <p class="status">${words.say("text.loading")}</p>
    <noscript><p><a href="${ready.content()}">${words.say("text.link")}</a></p></noscript>
    <template class="failed">
      <section class="failure-panel fault" role="alert" aria-labelledby="text-failed">
        <div class="top">
          <h2 id="text-failed" class="what">${words.say("text.failed.heading")}</h2>
          <p class="meaning">${words.say("text.failed.words")}</p>
        </div>
        <div class="choices">
          <a class="button" href="${ready.self()}">${words.say("failure.retry")}</a>
          <a href="${ready.eurLex()}" rel="external">${words.say("failure.action.eurLex")}<span aria-hidden="true"> ↗</span><span class="visually-hidden"> ${words.say("journal.opens")}</span></a>
        </div>
      </section>
    </template>
  </div>
</div>
