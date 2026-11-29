@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ComparePage
@param Frame frame
@param ComparePage page
<%-- Shows the Compare page of an act: the law on two days (ComparePage). While the viewer prepares
     the act, it is the preparing page (preparing.jte). After that it has the head of the act, the
     two days with the amending acts between them (components/period.jte), and then the changes, or what
     stands in their place: that the wording is the same, the status of a text that the viewer
     prepares now, or the failure panel.
     The changes are the comparison module's: a slot loads them from that module when both texts
     are built. For one provision, the slot loads the wording of the provision on the two days, and
     the steps between the days come after it (compare/steps.jte). While the slot loads, the reader
     first sees nothing, then a bar, then the shape of the page. A polite status line says what is
     compared.
     Its links are boosted, as on the Read page: each swaps in the #page of the page it links to.
     Only hx-boost is inherited, with its target, selection and swap. The slot loads with htmx
     attributes of its own. The view of the page is the comparison module's code, as the reader
     gave it: while the next page loads, the page shows the shape of the view that is coming.
     When the reader comes from the preparing page (arrived), the days and the text fade in. If
     texts appeared after the act was prepared and are being prepared now, a notice says so
     (arriving). --%>
@if(page instanceof ComparePage.Preparing preparing)
  @template.catalogue.preparing(frame = frame, title = frame.words().text(preparing.title()), masthead = preparing.masthead(), preparing = preparing.preparing())
@elseif(page instanceof ComparePage.Prepared prepared)
  @template.site.page(frame = frame, title = frame.words().text(prepared.title()), content = @`
    <div id="page" class="act-page" data-arrived="${prepared.arrived() ? "true" : null}" data-view="${prepared.view() != null ? prepared.view() : "differences"}" hx-boost:inherited="target:#page select:#page swap:outerHTML">
      @template.catalogue.skeletons()
      @template.catalogue.masthead(masthead = prepared.masthead(), words = frame.words())
      @if(prepared.arriving() != null)
        @template.catalogue.arriving(arriving = prepared.arriving(), words = frame.words())
      @endif
      @template.catalogue.components.period(compare = prepared.compare(), words = frame.words())
      @if(prepared.changes() instanceof ComparePage.Changes.Loading loading)
        <div id="text" class="text-slot" hx-get="${loading.differences()}" hx-trigger="load" hx-swap="innerHTML">
          <div class="loading-part" role="status" aria-busy="true">
            <p class="visually-hidden">${frame.words().say(loading.said())}</p>
            <div class="bar"></div>
            <div class="skeleton" data-shape="noted" aria-hidden="true"><i class="line short"></i><b class="block"></b><i class="line"></i><i class="line short"></i><b class="block"></b><i class="line"></i></div>
          </div>
          <noscript><p><a href="${loading.differences()}">${frame.words().say("compare.differences")}</a></p></noscript>
        </div>
      @elseif(prepared.changes() instanceof ComparePage.Changes.Same same)
        <section class="same-version" role="status">
          <p>${frame.words().say("compare.same")}</p>
          <p class="actions">
            <a class="button" href="${same.read()}" data-view="read">${frame.words().say(same.reading())}</a>
          </p>
        </section>
      @elseif(prepared.changes() instanceof ComparePage.Changes.Failed failed)
        @template.catalogue.text.failed(failure = failed.failure(), words = frame.words())
      @else
        @template.catalogue.text.arriving(words = frame.words())
      @endif
      @if(!prepared.compare().steps().isEmpty())
        @template.catalogue.compare.steps(compare = prepared.compare(), words = frame.words())
      @endif
    </div>
  `)
@endif
