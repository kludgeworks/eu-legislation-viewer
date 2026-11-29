@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HistoryPage
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.MastheadView
@param Frame frame
@param MastheadView masthead
@param HistoryPage page
<%-- The History page of an act: the history on a day, or the history of two days (HistoryPage). The
     page has the head of the act and the day control (day.jte). With one day, a line gives the
     state of the act itself. With two days, a line says how many amending acts changed the act
     between the days. Then comes the table of the amending acts, and the corrigenda in their own
     list, because a corrigendum has no day from which it applies. Each part is a component, which
     says its words in the language of the reader. htmx boosts the links and the forms. --%>
!{var words = frame.words();}
@template.site.page(frame = frame, title = words.text(page.title()), content = @`
  <div id="page" class="act-page" data-view="history" hx-boost:inherited="target:#page select:#page swap:outerMorph">
    @template.catalogue.skeletons()
    @template.catalogue.masthead(masthead = masthead, words = frame.words())
    <section class="history-page" aria-label="${words.text("history.label")}">
      <div class="day-row">
        @template.catalogue.day(day = page.picker(), words = words)
        @if(page.today() != null)<a class="today" href="${page.today()}">${words.say("history.today")}</a>@endif
      </div>
      @if(page instanceof HistoryPage.OnADay onADay)
        @template.catalogue.components.actStatus(words = words, day = onADay.day(), state = onADay.state(), read = onADay.read())
      @elseif(page instanceof HistoryPage.BetweenTwoDays between)
        @template.catalogue.components.daysBetween(words = words, first = between.first(), day = between.day(), said = between.said(), compare = between.compare())
      @endif
      @template.catalogue.components.amendingActs(words = words, page = page)
      @if(!page.corrigenda().isEmpty())
        <h2 class="title" id="corrigenda">${words.say("history.corrigenda.heading")}</h2>
        <p class="hint">${words.say("history.corrigenda.hint")}</p>
        @template.catalogue.components.corrigenda(words = words, corrigenda = page.corrigenda())
      @endif
    </section>
  </div>
`)
