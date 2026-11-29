@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
@param Frame frame
@param String eli
<%-- The page of an address that no act has: the Publications Office has no act with the ELI. --%>
@template.site.page(frame = frame, title = frame.words().text(dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.ActLookupPage.missing(eli)), content = @`
  <div id="page" class="act-page act-lookup">
    @template.catalogue.actlookup.missing(eli = eli, words = frame.words())
  </div>
`)
