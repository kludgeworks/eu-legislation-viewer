@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ReadPage
@param Frame frame
@param ReadPage page
<%-- Shows the Read page of an act: the law on one day (ReadPage). While the viewer prepares the
     act, it is the preparing page (preparing.jte). After that it has the head of the act, the
     Reading card and the text, or what stands in the place of the text: the status of a text that
     the viewer prepares now, or the failure panel.
     htmx boosts its links and the date form. Each one loads the page it links to and morphs this
     page into that one (outerMorph), and pushes its address. Thus a move between days does not
     reload the page. Only hx-boost is inherited, with its target, selection and swap. The element
     of the text has the identity of its text as its id and is kept (hx-preserve, text/ready.jte):
     a day with the same text does not load the text again. While the next page loads, the page
     shows its shape (skeletons, js/loading.js).
     When the reader comes from the preparing page (arrived), the card and the text fade in. If
     texts appeared after the act was prepared, a notice says so (arriving). The page then listens
     to the stream of the preparation, and asks for its own address again when the preparation
     changes. It morphs into the answer, so a text shows when it is ready. --%>
@if(page instanceof ReadPage.Preparing preparing)
  @template.catalogue.preparing(frame = frame, title = frame.words().text(preparing.title()), masthead = preparing.masthead(), preparing = preparing.preparing())
@elseif(page instanceof ReadPage.Prepared prepared)
  @template.site.page(frame = frame, title = frame.words().text(prepared.title()), content = @`
    <div id="page" class="act-page" data-arrived="${prepared.arrived() ? "true" : null}" data-view="read" hx-boost:inherited="target:#page select:#page swap:outerMorph">
      @template.catalogue.skeletons()
      @template.catalogue.masthead(masthead = prepared.masthead(), words = frame.words())
      @if(prepared.arriving() != null)
        @template.catalogue.arriving(arriving = prepared.arriving(), words = frame.words())
      @endif
      @if(prepared.stream() != null)
        <div hx-sse:connect="${prepared.stream()}" hx-sse:close="done" hx-get="${prepared.self()}" hx-trigger="render, done" hx-target="#page" hx-select="#page" hx-swap="outerMorph" hidden></div>
      @endif
      @template.catalogue.components.readingCard(words = frame.words(), reading = prepared.card())
      @if(prepared.text() instanceof ReadPage.TextRegion.Ready ready)
        @template.catalogue.text.ready(ready = ready, words = frame.words())
      @elseif(prepared.text() instanceof ReadPage.TextRegion.Failed failed)
        @template.catalogue.text.failed(failure = failed.failure(), words = frame.words())
      @else
        @template.catalogue.text.arriving(words = frame.words())
      @endif
    </div>
  `)
@endif
