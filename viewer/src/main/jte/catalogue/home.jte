@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HomePage
@param Frame frame
@param HomePage home
<%-- The home page (HomePage). Its large line says what the viewer does (the site bar has the name),
     then comes the Find an act box. After a search comes one more part: the results, the reason
     why there are none, the lookup of an act, or the panel that says that the lookup got no answer.
     At the end, three paragraphs say what this is, what it adds and what it is not, and a footer
     links to the About page, its Privacy, its API and the issues of the viewer on GitHub. The page
     leaves out the small search box of the site bar (search false). Each part is a component, which
     says its words in the language of the reader.
     For a CELEX number or ELI of an act that the catalogue does not have yet, the page says at once
     that it looks the act up, and the viewer looks it up in the background. The stream
     (hx-sse:connect) says when the lookup ends. If it found the act (done), htmx asks the lookup
     address, which goes to the act. Else the stream's message replaces the panel, and the stream
     with it: the line that no act has it, or that the Publications Office did not answer
     (catalogue/unanswered.jte). Without JavaScript, the head sends the browser to the lookup
     address, which waits for the lookup. --%>
!{var words = frame.words();}
@template.site.page(frame = frame, title = words.text(home.title()), search = false, head = @`@if(home instanceof HomePage.LookingUp looking)<noscript><meta http-equiv="refresh" content="0;url=${looking.href()}"></noscript>@endif`, content = @`
  <div class="home-page">
    <h1 class="purpose">${words.say("home.heading")}</h1>
    @template.catalogue.components.findAct(words = words, typed = home.typed(), examples = home.examples())
    @if(home instanceof HomePage.LookingUp looking)
      <div id="looking" role="status" hx-get="${looking.href()}" hx-trigger="done" hx-push-url="true" hx-target="body" hx-swap="innerHTML">
        @template.catalogue.components.looking(words = words, line = looking.line())
        <template class="failed">@template.catalogue.unanswered(unanswered = looking.unanswered(), words = words)</template>
        <div hx-sse:connect="${looking.events()}" hx-sse:close="done" hidden></div>
      </div>
    @elseif(home instanceof HomePage.NoAnswer noAnswer)
      @template.catalogue.unanswered(unanswered = noAnswer.unanswered(), words = words)
    @elseif(home instanceof HomePage.None none)
      <p class="none" role="status">${words.say(none.none())}</p>
    @elseif(home instanceof HomePage.Results results)
      @template.catalogue.components.searchResults(words = words, results = results)
    @endif
    <section class="about" aria-label="${words.text("home.about.label")}">
      <div class="part"><h2 class="topic">${words.say("home.about.is.heading")}</h2><p class="said">${words.say("home.about.is.words")}</p></div>
      <div class="part"><h2 class="topic">${words.say("home.about.adds.heading")}</h2><p class="said">${words.say("home.about.adds.words")}</p></div>
      <div class="part"><h2 class="topic">${words.say("home.about.not.heading")}</h2><p class="said">${words.say("home.about.not.words")}</p></div>
    </section>
    <footer class="foot"><a href="/about">${words.say("home.foot.about")}</a> · <a href="/about#privacy">${words.say("home.foot.privacy")}</a> · <a href="/api/docs">${words.say("home.foot.api")}</a> · <a href="https://github.com/kludgeworks/eu-legislation-viewer/issues" rel="external">${words.say("home.foot.issues")}<span aria-hidden="true"> ↗</span><span class="visually-hidden"> ${words.say("home.foot.issues.opens")}</span></a></footer>
  </div>
`)
