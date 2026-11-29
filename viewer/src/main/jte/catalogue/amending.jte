@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.AmendingPage
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.MastheadView
@param Frame frame
@param MastheadView masthead
@param AmendingPage page
<%-- The page of one amending act: what it changed in the act, and the state of each change on a
     day (AmendingPage). Under the head of the act come a link back to the history, the heading,
     the subject of the amending act with its Official Journal link, the day control, and one line
     with the state of the amending act. The groups are the changes that apply from the same day.
     The changes are in sequences, in the order of the text. Where the first version with the act
     integrates another act too, htmx loads a separate list below the sequences: the changes that
     this act or the other act made, where the data does not say which (comparison/either.jte).
     The corrigenda of the amending act come last. Each part is a component, which says its words
     in the language of the reader. htmx boosts the links and the forms. --%>
!{var words = frame.words();}
@template.site.page(frame = frame, title = words.text(page.title()), content = @`
  <div id="page" class="act-page" data-view="history" hx-boost:inherited="target:#page select:#page swap:outerHTML">
    @template.catalogue.skeletons()
    @template.catalogue.masthead(masthead = masthead, words = frame.words())
    <section class="amending-page" aria-labelledby="amending-head">
      <p class="crumb"><a href="${page.history()}"><span aria-hidden="true">‹ </span>${words.say(page.crumb())}</a></p>
      <h2 class="title" id="amending-head">${words.say(page.heading())}</h2>
      <p class="subject">@if(page.subject() != null)<span lang="${page.subjectLanguage()}">${page.subject()}</span> · @endif@template.catalogue.components.journalLink(words = words, href = page.eurLex(), journal = page.journal())</p>
      @template.catalogue.day(day = page.picker(), words = words)
      @template.catalogue.components.amendingStatus(words = words, day = page.day(), state = page.state(), clause = page.clause())
      @if(!page.groups().isEmpty())
        @template.catalogue.components.changeGroups(words = words, groups = page.groups())
      @endif
      @if(!page.sequences().isEmpty() && page.unordered() != null)
        <p class="hint">${words.say(page.unordered())}</p>
      @endif
      @for(var sequence : page.sequences())
        @template.catalogue.components.changeSequence(words = words, sequence = sequence, open = page.open())
      @endfor
      @if(page.either() != null)
        <div hx-get="${page.either()}" hx-trigger="load" hx-swap="outerHTML"></div>
      @endif
      @if(!page.corrigenda().isEmpty())
        <h2 class="title" id="corrigenda">${words.say("amending.corrigenda.heading")}</h2>
        @template.catalogue.components.corrigenda(words = words, corrigenda = page.corrigenda())
      @endif
    </section>
  </div>
`)
