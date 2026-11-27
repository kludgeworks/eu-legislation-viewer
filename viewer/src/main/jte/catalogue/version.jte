@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ArrivingView
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.MastheadView
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ReadingCard
@param Frame frame
@param MastheadView masthead
@param ReadingCard reading
@param gg.jte.Content text
@param boolean arrived = false
@param ArrivingView arriving = null
@param String stream = null
@param String self = null
<%-- Shows an act's page in Read mode. It has the act's head, the Reading card and
     the text. htmx boosts its links and the date form. Each one loads the page it links to, swaps
     in that page's #page for this one and pushes its address. Thus a move between days does not
     reload the page. Only hx-boost is inherited, with its target, selection and swap. The text loads
     with htmx attributes of its own. While the next page loads, the page shows its shape
     (skeletons, js/loading.js).
     When the reader comes from the preparing page (arrived), the cards and the text fade in. If
     versions appeared after the act was prepared and are being prepared now, a notice says so
     (arriving). The page then listens to the stream of the preparation (stream), and asks for its
     own address (self) again when the preparation changes. It morphs into the answer, so a text
     shows when it is ready.
     A move to another page morphs this page into that one (outerMorph). The element of the text
     has the identity of its text as its id and is kept (hx-preserve, text/ready.jte): a day with
     the same text does not load the text again. --%>
@template.layout.page(frame = frame, title = frame.words().text(reading.title()), content = @`
  <div id="page" class="${arrived ? "arrived" : null}" data-view="read" hx-boost:inherited="target:#page select:#page swap:outerMorph">
    @template.catalogue.skeletons()
    @template.catalogue.masthead(masthead = masthead, words = frame.words())
    @if(arriving != null)
      @template.catalogue.arriving(arriving = arriving, words = frame.words())
    @endif
    @if(stream != null)
      <div hx-sse:connect="${stream}" hx-sse:close="done" hx-get="${self}" hx-trigger="render, done" hx-target="#page" hx-select="#page" hx-swap="outerMorph" hidden></div>
    @endif
    @template.catalogue.components.readingCard(words = frame.words(), reading = reading)
    ${text}
  </div>
`)
