@import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web.view.HandbookContents
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Frame
@param Frame frame
@param String title
@param HandbookContents contents
@param gg.jte.Content content
<%-- Lays out a page of reference, About and the documentation of the API, as a handbook: a column
     of contents that stays in view, beside a column of reading width. The two pages have the same
     contents in the same place, so the page does not move when the reader goes from one to the
     other (catalogue/components/handbookContents.jte). The About page writes the same frame in
     Compose (Handbook.kt); HandbookTest keeps the two the same until this page moves too. --%>
@template.site.page(frame = frame, title = title, content = @`
  <div class="handbook-page">
    <page-contents class="beside">
      @template.catalogue.components.handbookContents(words = frame.words(), contents = contents)
    </page-contents>
    <article class="reference">${content}</article>
  </div>
`)
