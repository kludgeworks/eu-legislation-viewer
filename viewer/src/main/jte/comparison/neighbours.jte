@import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web.view.NeighbourView
@import dev.groknull.kludgeworks.eu.legislation.viewer.legaltext.LegalHtml
@import java.util.List
@import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
@param Words words
@param List<NeighbourView> rows
@param LegalHtml html
<%-- Shows the occurrences of a Synopsis fold when the reader opens it in place. Each occurrence is a row and
     is the same in both texts. --%>
@for(var row : rows)
  @template.comparison.neighbour(words = words, occurrence = row.occurrence(), element = row.element(), history = row.history(), html = html)
@endfor
