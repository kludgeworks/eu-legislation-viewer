@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.MastheadView
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.PreparingView
@param Frame frame
@param String title
@param MastheadView masthead
@param PreparingView preparing
<%-- Shows an act's page while the act is being prepared in its language. The page can be for a
     version or for a comparison. It has the act's head, with a mode switch that is not a link yet.
     Then come the progress panel and what is already known about the act.
     The stream (hx-sse:connect) says when the preparation changes: render while the act is being
     prepared, and done when it is settled. For each, htmx requests this address again and morphs
     the page into the answer, at the same address. It sends prepared, so that the content of the
     page fades in when the act is prepared.
     Beside the progress is a link back to the reader's last search results, if there are any.
     Without JavaScript, the page reloads every few seconds. The noscript refresh is in the head
     for this reason: a boosted request, such as Try again, parses what it swaps in without scripts.
     A noscript in the page body would then become active and reload the page. --%>
@template.site.page(frame = frame, title = title, head = @`<noscript><meta http-equiv="refresh" content="5"></noscript>`, content = @`
  <div id="page" class="act-page" hx-boost:inherited="true">
    @template.catalogue.masthead(masthead = masthead, words = frame.words())
    <div class="preparing" hx-get="${preparing.self()}" hx-trigger="render, done" hx-vals='{"prepared": true}' hx-target="#page" hx-select="#page" hx-swap="outerMorph">
      <section class="work" aria-labelledby="preparing-head">
        <p id="told" class="visually-hidden" aria-live="polite">${frame.words().say(preparing.progress().counts())}</p>
        <h2 id="preparing-head" class="topic">${frame.words().say("preparing.heading")}</h2>
        <p class="said">${frame.words().say(preparing.asked())}</p>
        @template.catalogue.preparing.progress(progress = preparing.progress(), words = frame.words())
        <p class="exit">${frame.words().say("preparing.leave")}</p>
      </section>
      <aside aria-labelledby="known-head">
        <h2 id="known-head" class="topic">${frame.words().say("preparing.known")}</h2>
        <dl class="list">
          @for(var fact : preparing.known())
            <dt class="term">${frame.words().say(fact.term())}</dt>
            @for(var detail : fact.details())
              <dd class="detail">${frame.words().say(detail)}</dd>
            @endfor
          @endfor
        </dl>
        <h2 class="topic">${frame.words().say("preparing.wait")}</h2>
        <p class="other"><a href="${preparing.eurLex()}" rel="external">${frame.words().say("failure.action.eurLex")}<span aria-hidden="true"> ↗</span><span class="visually-hidden"> ${frame.words().say("journal.opens")}</span></a>${frame.words().say("preparing.wait.eurLex")}</p>
        @if(frame.results() != null)
          <p class="other"><a href="${frame.results().href()}">${frame.words().say(dev.groknull.kludgeworks.eu.legislation.viewer.site.Message.of("failure.action.results").with("words", frame.results().words()))}</a></p>
        @endif
      </aside>
      <div hx-sse:connect="${preparing.events()}" hx-sse:close="done" hidden></div>
    </div>
  </div>
`)
